package com.example.petregistry.android.net;

/**
 * What the screens give to Backend.call(...): one method for the good answer, one for the error.
 * Both run on the main (UI) thread, so a screen may touch its views directly.
 * It is like a Promise's then/catch in TypeScript.
 */
public interface ApiCallback<T> {

    void onSuccess(T result);

    void onError(ApiError error);
}
