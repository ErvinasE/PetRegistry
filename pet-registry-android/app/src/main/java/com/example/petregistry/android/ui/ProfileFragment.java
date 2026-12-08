package com.example.petregistry.android.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentProfileBinding;
import com.example.petregistry.android.model.Dto;
import com.google.android.material.textfield.TextInputLayout;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * "Profilis": see and change my own data (requirement 3: a user changes only his own data), my average
 * rating, my public page, and log out.
 * Owner -> PUT /api/owners/{id}. Caretaker -> PUT /api/caretakers/{id}.
 * The username and the company are sent back unchanged (the server needs them; only the admin changes them).
 */
public class ProfileFragment extends BaseFragment {

    private FragmentProfileBinding b;
    private Dto.UserResponse me;
    private final Map<String, TextInputLayout> inputs = new LinkedHashMap<>();

    @Override
    protected String screenTitle() {
        return getString(R.string.profile_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentProfileBinding.inflate(inflater, container, false);
        inputs.put("firstName", b.firstNameLayout);
        inputs.put("lastName", b.lastNameLayout);
        inputs.put("email", b.emailLayout);
        inputs.put("phone", b.phoneLayout);
        inputs.put("address", b.addressLayout);
        inputs.put("bio", b.bioLayout);
        inputs.put("experienceYears", b.experienceLayout);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        boolean caretaker = backend().session().role() == Dto.Role.CARETAKER;
        b.addressLayout.setVisibility(caretaker ? View.GONE : View.VISIBLE);
        b.bioLayout.setVisibility(caretaker ? View.VISIBLE : View.GONE);
        b.experienceLayout.setVisibility(caretaker ? View.VISIBLE : View.GONE);
        b.server.setText(getString(R.string.profile_server, backend().baseUrl()));

        b.saveButton.setOnClickListener(v -> save(caretaker));
        b.publicButton.setOnClickListener(v -> {
            if (me == null) {
                return;
            }
            String fullName = me.firstName + " " + me.lastName;
            main().push(caretaker ? ProviderProfileFragment.forCaretaker(me.id, fullName)
                    : ProviderProfileFragment.forOwner(me.id, fullName));
        });
        b.logoutButton.setOnClickListener(v -> main().logout());

        load(api().me(), this::show);
    }

    private void show(Dto.UserResponse u) {
        me = u;
        Context c = requireContext();
        b.headline.setText(u.firstName + " " + u.lastName);
        b.summary.setText(c.getString(R.string.profile_role, Labels.role(c, u.role)) + "\n"
                + u.username + "\n"
                + c.getString(R.string.profile_rating, Fmt.rating(c, u.averageRating))
                + (u.companyName == null ? "" : "\n" + c.getString(R.string.pp_company, u.companyName)));
        b.firstName.setText(u.firstName);
        b.lastName.setText(u.lastName);
        b.email.setText(u.email);
        b.phone.setText(u.phone == null ? "" : u.phone);
        b.address.setText(u.address == null ? "" : u.address);
        b.bio.setText(u.bio == null ? "" : u.bio);
        b.experience.setText(u.experienceYears == null ? "" : String.valueOf(u.experienceYears));
    }

    private void save(boolean caretaker) {
        if (me == null) {
            return;
        }
        main().hideKeyboard();
        b.saveButton.setEnabled(false);
        if (caretaker) {
            Dto.CaretakerRequest body = new Dto.CaretakerRequest();
            body.username = me.username;
            body.firstName = text(b.firstName);
            body.lastName = text(b.lastName);
            body.email = text(b.email);
            body.phone = text(b.phone);
            body.bio = text(b.bio);
            String years = text(b.experience);
            if (!years.isEmpty()) {
                try {
                    body.experienceYears = Integer.valueOf(years);
                } catch (NumberFormatException e) {
                    b.saveButton.setEnabled(true);
                    b.experienceLayout.setError(getString(R.string.error_number));
                    return;
                }
            }
            body.companyId = me.companyId;
            load(api().updateCaretaker(me.id, body), t -> saved(), this::failed);
        } else {
            Dto.OwnerRequest body = new Dto.OwnerRequest();
            body.username = me.username;
            body.firstName = text(b.firstName);
            body.lastName = text(b.lastName);
            body.email = text(b.email);
            body.phone = text(b.phone);
            body.address = text(b.address);
            load(api().updateOwner(me.id, body), o -> saved(), this::failed);
        }
    }

    private void saved() {
        b.saveButton.setEnabled(true);
        for (TextInputLayout layout : inputs.values()) {
            layout.setError(null);
        }
        snack(R.string.profile_saved);
        load(api().me(), this::show);
    }

    private void failed(com.example.petregistry.android.net.ApiError error) {
        b.saveButton.setEnabled(true);
        showFieldErrors(error, inputs);
    }

    private static String text(EditText edit) {
        return edit.getText() == null ? "" : edit.getText().toString().trim();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
