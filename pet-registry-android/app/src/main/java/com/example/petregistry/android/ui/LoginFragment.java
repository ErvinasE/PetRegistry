package com.example.petregistry.android.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.petregistry.android.R;
import com.example.petregistry.android.databinding.FragmentLoginBinding;
import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.net.ApiCallback;
import com.example.petregistry.android.net.ApiError;

/**
 * Login screen (requirement 2). One tap -> Backend.login -> POST /api/auth/login.
 * The token is saved by Backend; then MainActivity shows the tabs for the role.
 * An administrator or a company manager is refused with "use the desktop program" (requirement 4).
 */
public class LoginFragment extends BaseFragment {

    private FragmentLoginBinding b;

    @Override
    protected String screenTitle() {
        return getString(R.string.login_title);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentLoginBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        b.loginButton.setOnClickListener(v -> login());
        b.registerButton.setOnClickListener(v -> main().push(new RegisterFragment()));
        b.serverButton.setOnClickListener(v -> askServer());
        b.password.setOnEditorActionListener((v, actionId, event) -> {
            login();
            return true;
        });
    }

    private void login() {
        b.usernameLayout.setError(null);
        b.passwordLayout.setError(null);
        String username = text(b.username);
        String password = text(b.password);
        if (username.isEmpty() || password.isEmpty()) {
            if (username.isEmpty()) {
                b.usernameLayout.setError(getString(R.string.login_required));
            }
            if (password.isEmpty()) {
                b.passwordLayout.setError(getString(R.string.login_required));
            }
            return;
        }
        main().hideKeyboard();
        setBusy(true);
        backend().login(username, password, new ApiCallback<Dto.LoginResponse>() {
            @Override
            public void onSuccess(Dto.LoginResponse result) {
                if (alive()) {
                    main().showHome();
                }
            }

            @Override
            public void onError(ApiError error) {
                if (alive()) {
                    setBusy(false);
                    showError(error);
                }
            }
        });
    }

    private void setBusy(boolean busy) {
        b.loginButton.setEnabled(!busy);
        b.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    /** The address of the API. The emulator reaches the PC at 10.0.2.2; a real phone needs the PC's Wi-Fi address. */
    private void askServer() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint(R.string.login_server_hint);
        input.setText(backend().baseUrl());
        input.setContentDescription(getString(R.string.login_server_title));
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout box = new android.widget.FrameLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        dialog()
                .setTitle(R.string.login_server_title)
                .setView(box)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> backend().setBaseUrl(input.getText().toString()))
                .show();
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
