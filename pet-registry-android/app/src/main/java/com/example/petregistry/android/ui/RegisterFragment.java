package com.example.petregistry.android.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentRegisterBinding;
import com.example.petregistry.android.model.Dto;
import com.google.android.material.textfield.TextInputLayout;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registration of a pet owner: POST /api/auth/register. The server checks every field and answers 400 with a
 * "fields" map; each message is shown under its own input (showFieldErrors).
 */
public class RegisterFragment extends BaseFragment {

    private FragmentRegisterBinding b;
    private final Map<String, TextInputLayout> inputs = new LinkedHashMap<>();

    @Override
    protected String screenTitle() {
        return getString(R.string.register_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentRegisterBinding.inflate(inflater, container, false);
        // the key is the JSON name of the field in the server's answer
        inputs.put("username", b.usernameLayout);
        inputs.put("password", b.passwordLayout);
        inputs.put("firstName", b.firstNameLayout);
        inputs.put("lastName", b.lastNameLayout);
        inputs.put("email", b.emailLayout);
        inputs.put("phone", b.phoneLayout);
        inputs.put("address", b.addressLayout);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        b.registerButton.setOnClickListener(v -> register());
    }

    private void register() {
        Dto.OwnerRequest body = new Dto.OwnerRequest();
        body.username = text(b.username);
        body.password = text(b.password);
        body.firstName = text(b.firstName);
        body.lastName = text(b.lastName);
        body.email = text(b.email);
        body.phone = text(b.phone);
        body.address = text(b.address);
        main().hideKeyboard();
        b.registerButton.setEnabled(false);
        load(api().register(body), owner -> {
            main().snack(getString(R.string.register_done));
            main().pop();
        }, error -> {
            b.registerButton.setEnabled(true);
            showFieldErrors(error, inputs);
        });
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
