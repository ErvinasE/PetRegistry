package com.example.petregistry.android.ui;

import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.petregistry.android.MainActivity;
import com.example.petregistry.android.R;
import com.example.petregistry.android.net.ApiCallback;
import com.example.petregistry.android.net.ApiError;
import com.example.petregistry.android.net.ApiService;
import com.example.petregistry.android.net.Backend;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Map;
import java.util.function.Consumer;

import retrofit2.Call;

/**
 * Shared helpers of all screens (fragments).
 * <p>
 * The most important one is load(call, onOk): it sends a call and runs onOk when the answer arrives.
 * The answer may come after the user has left the screen (the view is gone), so load() checks alive()
 * first; without that check the app would crash when it touches a view that no longer exists.
 */
public abstract class BaseFragment extends Fragment {

    /** The text in the toolbar while this screen is shown. */
    protected abstract String screenTitle();

    @Override
    public void onResume() {
        super.onResume();
        main().setScreenTitle(screenTitle());
    }

    protected MainActivity main() {
        return (MainActivity) requireActivity();
    }

    protected Backend backend() {
        return Backend.get();
    }

    protected ApiService api() {
        return Backend.get().api();
    }

    /** True while the screen is on the display and its views can be used. */
    protected boolean alive() {
        return isAdded() && getView() != null;
    }

    protected <T> void load(Call<T> call, Consumer<T> ok) {
        load(call, ok, this::showError);
    }

    protected <T> void load(Call<T> call, Consumer<T> ok, Consumer<ApiError> error) {
        backend().call(call, new ApiCallback<T>() {
            @Override
            public void onSuccess(T result) {
                if (alive()) {
                    ok.accept(result);
                }
            }

            @Override
            public void onError(ApiError e) {
                if (alive()) {
                    error.accept(e);
                }
            }
        });
    }

    /** The text for the user: the message of the server (it is Lithuanian), or a general text. */
    protected String errorText(ApiError e) {
        if (e.isNetwork()) {
            return getString(R.string.error_network);
        }
        String text = e.summary();
        if (!text.isEmpty()) {
            return text;
        }
        return e.status == 403 ? getString(R.string.error_forbidden) : getString(R.string.error_generic);
    }

    protected void showError(ApiError e) {
        if (isAdded()) {
            main().snack(errorText(e));
        }
    }

    protected void snack(@StringRes int res) {
        if (isAdded()) {
            main().snack(getString(res));
        }
    }

    protected void snack(String text) {
        if (isAdded()) {
            main().snack(text);
        }
    }

    /**
     * Form errors: the server's "fields" map names the inputs ({"petId": "..."}). Each message is put next to
     * its input; whatever has no input is shown in the snack bar. The keys of "inputs" are the JSON field names.
     */
    protected void showFieldErrors(ApiError e, Map<String, TextInputLayout> inputs) {
        for (TextInputLayout layout : inputs.values()) {
            layout.setError(null);
        }
        StringBuilder rest = new StringBuilder();
        if (e.fields.isEmpty()) {
            showError(e);
            return;
        }
        for (Map.Entry<String, String> field : e.fields.entrySet()) {
            TextInputLayout layout = inputs.get(field.getKey());
            if (layout != null) {
                layout.setError(field.getValue());
            } else {
                if (rest.length() > 0) {
                    rest.append('\n');
                }
                rest.append(field.getValue());
            }
        }
        if (rest.length() > 0) {
            snack(rest.toString());
        }
    }

    protected void confirmDelete(Runnable onYes) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.confirm_delete_title)
                .setMessage(R.string.confirm_delete_text)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> onYes.run())
                .show();
    }

    protected AlertDialog.Builder dialog() {
        return new MaterialAlertDialogBuilder(requireContext());
    }
}
