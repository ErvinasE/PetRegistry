package com.example.petregistry.android.net;

import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Builds Retrofit + OkHttp for one server address and sends the calls.
 * <p>
 * It has no Android classes, so the unit tests can run it on the PC against a fake server (MockWebServer).
 * Three jobs:
 * 1. an interceptor (a small piece that sees every request) adds "Authorization: Bearer token" when we have a token;
 * 2. call(...) sends a Call and gives the result to an ApiCallback, with errors turned into ApiError;
 * 3. a 401 answer to a request that carried a token means "the login is over": we tell the app once.
 */
public class ApiClient {

    /** Gives the current token (or null). It is asked for every request, so a new login is used at once. */
    public interface TokenProvider {
        String token();
    }

    private final ApiService api;
    private final OkHttpClient http;
    private final String baseUrl;
    private final TokenProvider tokens;
    private final Runnable onUnauthorized;

    /**
     * @param callbackExecutor where the callbacks run: the main thread on Android, the same thread in tests
     */
    public ApiClient(String baseUrl, TokenProvider tokens, Runnable onUnauthorized,
                     Executor callbackExecutor, boolean log) {
        this.baseUrl = baseUrl;
        this.tokens = tokens;
        this.onUnauthorized = onUnauthorized;

        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .addInterceptor(new AuthInterceptor());
        if (log) {
            // Prints each request and answer line in Logcat (tag "OkHttp"), but not the bodies (they hold passwords)
            builder.addInterceptor(new HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC));
        }
        http = builder.build();

        api = new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(http)
                .callbackExecutor(callbackExecutor)
                .addConverterFactory(GsonConverterFactory.create(Json.gson()))
                .build()
                .create(ApiService.class);
    }

    public ApiService api() {
        return api;
    }

    public OkHttpClient http() {
        return http;
    }

    public String baseUrl() {
        return baseUrl;
    }

    /** Adds the Authorization header to every request when there is a token. */
    private class AuthInterceptor implements Interceptor {
        @Override
        public okhttp3.Response intercept(Chain chain) throws IOException {
            Request request = chain.request();
            String token = tokens.token();
            if (token != null && request.header("Authorization") == null) {
                request = request.newBuilder().header("Authorization", "Bearer " + token).build();
            }
            return chain.proceed(request);
        }
    }

    /** Sends the call (in the background) and reports the result to the callback. */
    public <T> void call(Call<T> call, ApiCallback<T> callback) {
        final boolean hadToken = tokens.token() != null;
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> c, Response<T> response) {
                if (response.isSuccessful()) {
                    callback.onSuccess(response.body());
                    return;
                }
                ApiError error = ApiError.parse(response.code(), readBody(response.errorBody()));
                if (error.isUnauthorized() && hadToken && onUnauthorized != null) {
                    onUnauthorized.run();
                }
                callback.onError(error);
            }

            @Override
            public void onFailure(Call<T> c, Throwable t) {
                if (c.isCanceled()) {
                    return;     // the screen left: nobody waits for the answer
                }
                callback.onError(ApiError.network(t.getMessage()));
            }
        });
    }

    private static String readBody(ResponseBody body) {
        if (body == null) {
            return null;
        }
        try {
            return body.string();
        } catch (IOException e) {
            return null;
        }
    }
}
