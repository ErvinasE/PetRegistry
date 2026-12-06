package com.example.petregistry.android.net;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.example.petregistry.android.BuildConfig;
import com.example.petregistry.android.R;
import com.example.petregistry.android.model.Dto;

import retrofit2.Call;

/**
 * The one door from the screens to the server (a "repository" in the layer picture
 * ui -> repository -> ApiService). Screens never build URLs or read tokens themselves.
 * <p>
 * A singleton: there is one Backend for the whole app. It owns the SessionStore (who is logged in)
 * and an ApiClient for the current server address.
 */
public final class Backend {

    /** The main activity listens: when the login is over (HTTP 401) it shows the login screen. */
    public interface SessionListener {
        void onSessionExpired();
    }

    private static Backend instance;

    private final Context app;
    private final SessionStore session;
    private final Handler main = new Handler(Looper.getMainLooper());
    private ApiClient client;
    private SessionListener listener;

    private Backend(Context context) {
        this.app = context.getApplicationContext();
        this.session = new SessionStore(app);
        rebuildClient();
    }

    public static synchronized Backend init(Context context) {
        if (instance == null) {
            instance = new Backend(context);
        }
        return instance;
    }

    public static Backend get() {
        if (instance == null) {
            throw new IllegalStateException("Backend.init(context) was not called");
        }
        return instance;
    }

    private void rebuildClient() {
        client = new ApiClient(session.baseUrl(), session::token, this::sessionExpired, main::post,
                BuildConfig.DEBUG);
    }

    private void sessionExpired() {
        session.clear();
        if (listener != null) {
            listener.onSessionExpired();
        }
    }

    public void setSessionListener(SessionListener listener) {
        this.listener = listener;
    }

    public SessionStore session() {
        return session;
    }

    public ApiService api() {
        return client.api();
    }

    public ApiClient client() {
        return client;
    }

    /** Changes the server address (login screen, "Serveris"). */
    public void setBaseUrl(String url) {
        session.setBaseUrl(url);
        rebuildClient();
    }

    public String baseUrl() {
        return session.baseUrl();
    }

    /** Sends a call. The callback runs on the main thread. */
    public <T> void call(Call<T> call, ApiCallback<T> callback) {
        client.call(call, callback);
    }

    /**
     * Login. Only pet owners and caretakers may use the app (requirement 4): an administrator or a company
     * manager gets the message "use the desktop program" and nothing is saved.
     */
    public void login(String username, String password, ApiCallback<Dto.LoginResponse> callback) {
        call(api().login(new Dto.LoginRequest(username, password)), new ApiCallback<Dto.LoginResponse>() {
            @Override
            public void onSuccess(Dto.LoginResponse result) {
                if (result.role != Dto.Role.PET_OWNER && result.role != Dto.Role.CARETAKER) {
                    callback.onError(new ApiError(403, app.getString(R.string.error_use_desktop), null));
                    return;
                }
                session.save(result);
                callback.onSuccess(result);
            }

            @Override
            public void onError(ApiError error) {
                callback.onError(error);
            }
        });
    }

    public void logout() {
        session.clear();
    }
}
