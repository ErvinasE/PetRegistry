package com.example.petregistry.android.ui;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentReportBinding;
import com.example.petregistry.android.databinding.ItemPhotoBinding;
import com.example.petregistry.android.model.Dto;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

/**
 * Doing the service (requirement 11): what the caretaker did, was the pet fed, how far was the walk,
 * photos and incidents. The caretaker of the reservation can write it while the visit is IN_PROGRESS or COMPLETED;
 * the owner sees it read-only (the server checks the same: PUT .../report is for the assigned caretaker only).
 * <p>
 * Photos: the camera app takes the picture into a file of ours (FileProvider gives it a safe address);
 * we shrink it and send it as multipart/form-data (POST /api/reservations/{id}/photos).
 * The pictures themselves are shown with Glide, with the Authorization header (the server checks the role).
 */
public class ReportFragment extends BaseFragment {

    private static final String ARG_ID = "id";

    private FragmentReportBinding b;
    private int reservationId;
    private boolean canEdit;
    private Dto.Report report;
    private Uri cameraUri;
    private File cameraFile;
    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, TextInputLayout> inputs = new LinkedHashMap<>();

    private final ActivityResultLauncher<Uri> takePicture = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), ok -> {
                if (ok && cameraUri != null) {
                    upload(cameraUri);
                }
            });

    private final ActivityResultLauncher<String> pickPicture = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    upload(uri);
                }
            });

    public static ReportFragment create(int reservationId) {
        ReportFragment f = new ReportFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_ID, reservationId);
        f.setArguments(args);
        return f;
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.rep_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        reservationId = requireArguments().getInt(ARG_ID);
        b = FragmentReportBinding.inflate(inflater, container, false);
        inputs.put("actionsDescription", b.actionsLayout);
        inputs.put("walkDistanceKm", b.distanceLayout);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        b.saveButton.setOnClickListener(v -> save());
        b.cameraButton.setOnClickListener(v -> openCamera());
        b.galleryButton.setOnClickListener(v -> pickPicture.launch("image/*"));
        b.incidentButton.setOnClickListener(v -> addIncident());

        // the walk distance only makes sense for a dog walking service: ask which service this is
        load(api().reservation(reservationId), r -> load(api().service(r.serviceId), s ->
                b.distanceLayout.setVisibility(s.type == Dto.ServiceType.DOG_WALKING ? View.VISIBLE : View.GONE)));
        loadReport();
    }

    private void loadReport() {
        load(api().report(reservationId), r -> {
            report = r;
            boolean caretaker = backend().session().role() == Dto.Role.CARETAKER;
            boolean visit = r.status == Dto.ReservationStatus.IN_PROGRESS || r.status == Dto.ReservationStatus.COMPLETED;
            canEdit = caretaker && visit;
            show(r);
        });
    }

    private void show(Dto.Report r) {
        Context c = requireContext();
        b.times.setText(c.getString(R.string.rep_times,
                r.actualStart == null ? "–" : Fmt.dateTime(r.actualStart),
                r.actualEnd == null ? "–" : Fmt.dateTime(r.actualEnd)));

        b.actions.setText(r.actionsDescription == null ? "" : r.actionsDescription);
        b.fed.setChecked(r.fed != null && r.fed);
        b.distance.setText(r.walkDistanceKm == null ? "" : r.walkDistanceKm.stripTrailingZeros().toPlainString());

        // read-only for everyone who may not write
        b.actions.setEnabled(canEdit);
        b.fed.setEnabled(canEdit);
        b.distance.setEnabled(canEdit);
        b.saveButton.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        b.photoButtons.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        b.incidentButton.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        b.readOnlyNote.setVisibility(canEdit ? View.GONE : View.VISIBLE);

        showPhotos(r.photos);
        showIncidents(r.incidents);
    }

    private void save() {
        Dto.ReportRequest body = new Dto.ReportRequest();
        body.actionsDescription = b.actions.getText() == null ? "" : b.actions.getText().toString().trim();
        body.fed = b.fed.isChecked();
        String distance = b.distance.getText() == null ? "" : b.distance.getText().toString().trim().replace(',', '.');
        if (b.distanceLayout.getVisibility() == View.VISIBLE && !distance.isEmpty()) {
            try {
                body.walkDistanceKm = new BigDecimal(distance);
            } catch (NumberFormatException e) {
                b.distanceLayout.setError(getString(R.string.error_number));
                return;
            }
        }
        main().hideKeyboard();
        load(api().saveReport(reservationId, body), r -> {
            report = r;
            snack(R.string.saved);
            show(r);
        }, error -> showFieldErrors(error, inputs));
    }

    // ---------------------------------------------------------------------------------------------
    // photos
    // ---------------------------------------------------------------------------------------------

    private void showPhotos(List<Dto.Photo> photos) {
        b.photos.removeAllViews();
        b.noPhotos.setVisibility(photos.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (Dto.Photo photo : photos) {
            ItemPhotoBinding v = ItemPhotoBinding.inflate(inflater, b.photos, false);
            showImage(photo.url, v.getRoot());
            v.getRoot().setOnClickListener(x -> openPhoto(photo));
            if (canEdit) {
                v.getRoot().setOnLongClickListener(x -> {
                    confirmDelete(() -> load(api().deletePhoto(photo.id), r -> loadReport()));
                    return true;
                });
            }
            b.photos.addView(v.getRoot());
        }
    }

    /** Glide loads the picture from the server with our token in the header. */
    private void showImage(String url, ImageView target) {
        String base = backend().baseUrl();
        String full = url.startsWith("http") ? url : base + (url.startsWith("/") ? url.substring(1) : url);
        GlideUrl glideUrl = new GlideUrl(full, new LazyHeaders.Builder()
                .addHeader("Authorization", "Bearer " + backend().session().token()).build());
        Glide.with(this).load(glideUrl).centerCrop().into(target);
    }

    private void openPhoto(Dto.Photo photo) {
        ImageView image = new ImageView(requireContext());
        image.setAdjustViewBounds(true);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setContentDescription(getString(R.string.rep_photo));
        String base = backend().baseUrl();
        String full = photo.url.startsWith("http") ? photo.url
                : base + (photo.url.startsWith("/") ? photo.url.substring(1) : photo.url);
        Glide.with(this).load(new GlideUrl(full, new LazyHeaders.Builder()
                .addHeader("Authorization", "Bearer " + backend().session().token()).build())).into(image);
        dialog().setView(image).setPositiveButton(R.string.close, null).show();
    }

    private void openCamera() {
        try {
            File dir = new File(requireContext().getCacheDir(), "photos");
            if (!dir.exists() && !dir.mkdirs()) {
                snack(R.string.rep_photo_error);
                return;
            }
            cameraFile = new File(dir, "camera_" + System.currentTimeMillis() + ".jpg");
            cameraUri = FileProvider.getUriForFile(requireContext(),
                    requireContext().getPackageName() + ".fileprovider", cameraFile);
            takePicture.launch(cameraUri);
        } catch (RuntimeException e) {
            snack(R.string.rep_no_camera);
        }
    }

    /** Shrinks the picture in the background, then sends it. */
    private void upload(Uri source) {
        Context context = requireContext().getApplicationContext();
        snack(R.string.rep_uploading);
        background.execute(() -> {
            try {
                File out = new File(new File(context.getCacheDir(), "photos"), "upload_" + System.currentTimeMillis() + ".jpg");
                File parent = out.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw new java.io.IOException("no folder");
                }
                ImageUtil.shrink(context, source, out);
                main.post(() -> {
                    if (!alive()) {
                        return;
                    }
                    RequestBody body = RequestBody.create(out, MediaType.parse("image/jpeg"));
                    MultipartBody.Part part = MultipartBody.Part.createFormData("file", "photo.jpg", body);
                    load(api().uploadPhoto(reservationId, part), photo -> {
                        snack(R.string.rep_uploaded);
                        loadReport();
                    });
                });
            } catch (java.io.IOException | RuntimeException e) {
                main.post(() -> {
                    if (alive()) {
                        snack(R.string.rep_photo_error);
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------------------------------------
    // incidents
    // ---------------------------------------------------------------------------------------------

    private void showIncidents(List<Dto.Incident> incidents) {
        Context c = requireContext();
        List<RowAdapter.Row> rows = new ArrayList<>();
        for (Dto.Incident i : incidents) {
            rows.add(new RowAdapter.Row(i, i.description)
                    .subtitle(i.reportedByName)
                    .meta(Fmt.dateTime(i.createdAt)));
        }
        b.noIncidents.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        RowViews.fill(b.incidents, rows, null, canEdit ? row -> confirmDelete(() ->
                load(api().deleteIncident(((Dto.Incident) row.tag).id), r -> loadReport())) : null);
    }

    private void addIncident() {
        EditText input = new EditText(requireContext());
        input.setHint(R.string.rep_incident_hint);
        input.setMinLines(3);
        input.setGravity(android.view.Gravity.TOP);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        FrameLayout box = new FrameLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        dialog()
                .setTitle(R.string.rep_incident_add)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.send, (d, w) ->
                        load(api().addIncident(reservationId, new Dto.IncidentRequest(input.getText().toString().trim())),
                                i -> {
                                    snack(R.string.saved);
                                    loadReport();
                                }))
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }

    @Override
    public void onDestroy() {
        background.shutdown();
        super.onDestroy();
    }
}
