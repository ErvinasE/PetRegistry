package com.example.petregistry.android.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentReservationDetailBinding;
import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.net.ApiCallback;
import com.example.petregistry.android.net.ApiError;

import java.util.ArrayList;
import java.util.List;

/**
 * One reservation. What the buttons do depends on the ROLE and the STATUS (requirement 9), the same rules
 * that the server checks (PATCH /api/reservations/{id}/status?to=...):
 * owner: PENDING -> edit, cancel; CONFIRMED -> cancel.
 * caretaker: PENDING -> confirm or reject; CONFIRMED -> start; IN_PROGRESS -> complete.
 * The server is the judge: if the app showed a wrong button, the server would answer 403 or 409.
 */
public class ReservationDetailFragment extends BaseFragment {

    private static final String ARG_ID = "id";

    private FragmentReservationDetailBinding b;
    private int reservationId;
    private Dto.Reservation reservation;
    private boolean caretaker;

    public static ReservationDetailFragment create(int id) {
        ReservationDetailFragment f = new ReservationDetailFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_ID, id);
        f.setArguments(args);
        return f;
    }

    @Override
    protected String screenTitle() {
        return getString(R.string.res_detail_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        reservationId = requireArguments().getInt(ARG_ID);
        caretaker = backend().session().role() == Dto.Role.CARETAKER;
        b = FragmentReservationDetailBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        b.btnConfirm.setOnClickListener(v -> change(Dto.ReservationStatus.CONFIRMED));
        b.btnReject.setOnClickListener(v -> change(Dto.ReservationStatus.REJECTED));
        b.btnStart.setOnClickListener(v -> change(Dto.ReservationStatus.IN_PROGRESS));
        b.btnComplete.setOnClickListener(v -> change(Dto.ReservationStatus.COMPLETED));
        b.btnCancel.setOnClickListener(v -> dialog()
                .setTitle(R.string.act_cancel_reservation)
                .setMessage(R.string.act_cancel_question)
                .setNegativeButton(R.string.no, null)
                .setPositiveButton(R.string.yes, (d, w) -> change(Dto.ReservationStatus.CANCELLED))
                .show());
        b.btnEdit.setOnClickListener(v -> main().push(
                BookFragment.forReservation(reservationId, reservation.serviceId)));
        b.btnChat.setOnClickListener(v -> main().push(ChatFragment.create(reservationId)));
        b.btnReport.setOnClickListener(v -> main().push(ReportFragment.create(reservationId)));
        b.btnReview.setOnClickListener(v -> main().push(ReviewFormFragment.create(reservationId)));
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        load(api().reservation(reservationId), r -> {
            reservation = r;
            show(r);
            loadUnread();
            if (r.status == Dto.ReservationStatus.COMPLETED) {
                loadReviews();
            } else {
                b.reviews.removeAllViews();
                b.reviewsTitle.setVisibility(View.GONE);
                b.btnReview.setVisibility(View.GONE);
            }
        });
    }

    private void show(Dto.Reservation r) {
        Context c = requireContext();
        b.title.setText(r.serviceTitle);
        b.statusBadge.setText(Labels.status(c, r.status));
        b.statusBadge.getBackground().mutate().setTint(Labels.statusColor(c, r.status));

        StringBuilder info = new StringBuilder();
        info.append(c.getString(R.string.res_info_pet, r.petName)).append('\n');
        if (caretaker) {
            info.append(c.getString(R.string.res_info_owner, r.ownerName)).append('\n');
        } else {
            info.append(c.getString(R.string.res_info_caretaker,
                    r.caretakerName == null ? c.getString(R.string.no_caretaker_yet) : r.caretakerName)).append('\n');
        }
        info.append(c.getString(R.string.res_info_time, Fmt.dateTime(r.start), Fmt.dateTime(r.end))).append('\n');
        info.append(c.getString(R.string.res_info_price, Fmt.money(c, r.price)));
        b.info.setText(info.toString());

        Dto.ReservationStatus s = r.status;
        b.btnConfirm.setVisibility(caretaker && s == Dto.ReservationStatus.PENDING ? View.VISIBLE : View.GONE);
        b.btnReject.setVisibility(caretaker && s == Dto.ReservationStatus.PENDING ? View.VISIBLE : View.GONE);
        b.btnStart.setVisibility(caretaker && s == Dto.ReservationStatus.CONFIRMED ? View.VISIBLE : View.GONE);
        b.btnComplete.setVisibility(caretaker && s == Dto.ReservationStatus.IN_PROGRESS ? View.VISIBLE : View.GONE);
        b.btnEdit.setVisibility(!caretaker && s == Dto.ReservationStatus.PENDING ? View.VISIBLE : View.GONE);
        b.btnCancel.setVisibility(!caretaker && (s == Dto.ReservationStatus.PENDING
                || s == Dto.ReservationStatus.CONFIRMED) ? View.VISIBLE : View.GONE);

        // the report (what the caretaker did) exists once the visit began
        boolean started = s == Dto.ReservationStatus.IN_PROGRESS || s == Dto.ReservationStatus.COMPLETED;
        b.btnReport.setVisibility(started ? View.VISIBLE : View.GONE);
        b.btnReport.setText(caretaker ? R.string.act_report_write : R.string.act_report);

        // a profile button: the owner opens the caretaker, the caretaker opens the owner's reviews
        if (caretaker) {
            b.btnProfile.setVisibility(View.VISIBLE);
            b.btnProfile.setText(R.string.act_owner_profile);
            b.btnProfile.setOnClickListener(v -> main().push(
                    ProviderProfileFragment.forOwner(r.ownerId, r.ownerName)));
        } else if (r.caretakerId != null) {
            b.btnProfile.setVisibility(View.VISIBLE);
            b.btnProfile.setText(R.string.act_profile);
            b.btnProfile.setOnClickListener(v -> main().push(
                    ProviderProfileFragment.forCaretaker(r.caretakerId, r.caretakerName)));
        } else {
            b.btnProfile.setVisibility(View.GONE);
        }
    }

    /** The chat button shows how many messages are unread (red number in the title of the button). */
    private void loadUnread() {
        backend().call(api().unread(), new ApiCallback<Dto.UnreadSummary>() {
            @Override
            public void onSuccess(Dto.UnreadSummary summary) {
                if (!alive()) {
                    return;
                }
                long count = 0;
                if (summary != null) {
                    for (Dto.UnreadEntry e : summary.reservations) {
                        if (e.reservationId == reservationId) {
                            count = e.unread;
                        }
                    }
                }
                b.btnChat.setText(count > 0 ? getString(R.string.act_chat_unread, count) : getString(R.string.act_chat));
            }

            @Override
            public void onError(ApiError error) {
            }
        });
    }

    private void change(Dto.ReservationStatus to) {
        load(api().changeStatus(reservationId, to), r -> {
            snack(getString(R.string.res_status_changed, Labels.status(requireContext(), r.status)));
            reservation = r;
            refresh();
        });
    }

    private void loadReviews() {
        load(api().reservationReviews(reservationId), reviews -> {
            Context c = requireContext();
            List<RowAdapter.Row> rows = new ArrayList<>();
            for (Dto.Review r : reviews) {
                String text = r.comment == null || r.comment.isEmpty() ? "" : r.comment;
                String meta = r.petBehaviorRating == null ? null
                        : c.getString(R.string.review_pet_behavior_line, Fmt.stars(r.petBehaviorRating));
                rows.add(new RowAdapter.Row(r, Fmt.stars(r.rating) + "  " + r.authorName)
                        .subtitle(text)
                        .meta(meta == null ? c.getString(R.string.review_about, r.targetName)
                                : c.getString(R.string.review_about, r.targetName) + " · " + meta));
            }
            b.reviewsTitle.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);
            RowViews.fill(b.reviews, rows, null, null);

            // can the user still write a review? One per person, only after COMPLETED:
            // the button shows only while somebody is left that I have not reviewed
            load(api().reviewTargets(reservationId), targets -> {
                boolean left = !ReviewFormFragment.remaining(targets, reviews, backend().session().userId()).isEmpty();
                b.btnReview.setVisibility(left ? View.VISIBLE : View.GONE);
            }, error -> b.btnReview.setVisibility(View.GONE));
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
