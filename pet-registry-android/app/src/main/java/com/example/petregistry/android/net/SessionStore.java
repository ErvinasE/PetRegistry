package com.example.petregistry.android.net;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.petregistry.android.BuildConfig;
import com.example.petregistry.android.model.Dto;

/**
 * Remembers who is logged in and the server address, in SharedPreferences
 * (a small key-value file in the private folder of the app, like localStorage in a browser).
 * <p>
 * Trade-off: the token is stored as plain text. EncryptedSharedPreferences would encrypt it, but it is
 * deprecated and adds a library; the file is private to the app and the token lives only 12 hours,
 * so for a course project plain SharedPreferences is a fair choice.
 */
public class SessionStore {

    private static final String FILE = "pet_registry_session";

    private final SharedPreferences prefs;

    public SessionStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public void save(Dto.LoginResponse login) {
        prefs.edit()
                .putString("token", login.token)
                .putInt("userId", login.id)
                .putString("role", login.role.name())
                .putString("fullName", login.fullName)
                .putInt("companyId", login.companyId == null ? -1 : login.companyId)
                .apply();
    }

    public void clear() {
        // the server address is a setting, not a part of the login: keep it
        prefs.edit().remove("token").remove("userId").remove("role").remove("fullName").remove("companyId").apply();
    }

    public boolean isLoggedIn() {
        return token() != null && role() != null;
    }

    public String token() {
        return prefs.getString("token", null);
    }

    public int userId() {
        return prefs.getInt("userId", -1);
    }

    public String fullName() {
        return prefs.getString("fullName", "");
    }

    public Dto.Role role() {
        String name = prefs.getString("role", null);
        if (name == null) {
            return null;
        }
        try {
            return Dto.Role.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Always ends with "/" (Retrofit needs it). */
    public String baseUrl() {
        return normalizeUrl(prefs.getString("baseUrl", BuildConfig.DEFAULT_API_URL));
    }

    public void setBaseUrl(String url) {
        prefs.edit().putString("baseUrl", normalizeUrl(url)).apply();
    }

    public static String normalizeUrl(String url) {
        String u = url == null ? "" : url.trim();
        if (u.isEmpty()) {
            return BuildConfig.DEFAULT_API_URL;
        }
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "http://" + u;
        }
        return u.endsWith("/") ? u : u + "/";
    }
}
