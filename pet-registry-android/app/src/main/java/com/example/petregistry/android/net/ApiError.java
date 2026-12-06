package com.example.petregistry.android.net;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One error from the server (or from the network), in one simple shape.
 * <p>
 * The server answers errors as JSON (ProblemDetail):
 * {"status":400,"title":"Bad Request","detail":"Neteisingi duomenys","fields":{"petId":"Šis gyvūnas ..."}}
 * 400 = wrong data (fields tells which input), 401 = no/bad token or wrong password, 403 = role may not do it,
 * 404 = not found, 409 = a business rule refuses. status 0 = no answer at all (network problem).
 */
public final class ApiError {

    public final int status;
    public final String detail;
    public final Map<String, String> fields;

    public ApiError(int status, String detail, Map<String, String> fields) {
        this.status = status;
        this.detail = detail;
        this.fields = fields == null ? new LinkedHashMap<>() : fields;
    }

    /** Builds an error from the HTTP status and the text of the body (the body may be empty or not JSON). */
    public static ApiError parse(int status, String body) {
        String detail = null;
        Map<String, String> fields = new LinkedHashMap<>();
        if (body != null && !body.isEmpty()) {
            try {
                JsonObject obj = Json.gson().fromJson(body, JsonObject.class);
                if (obj != null) {
                    JsonElement d = obj.get("detail");
                    if (d != null && !d.isJsonNull()) {
                        detail = d.getAsString();
                    }
                    JsonElement f = obj.get("fields");
                    if (f != null && f.isJsonObject()) {
                        for (Map.Entry<String, JsonElement> e : f.getAsJsonObject().entrySet()) {
                            fields.put(e.getKey(), e.getValue().getAsString());
                        }
                    }
                }
            } catch (RuntimeException ignored) {
                // not JSON: keep detail null, the caller shows a general text
            }
        }
        return new ApiError(status, detail, fields);
    }

    public static ApiError network(String message) {
        return new ApiError(0, message, null);
    }

    public boolean isNetwork() {
        return status == 0;
    }

    public boolean isUnauthorized() {
        return status == 401;
    }

    /** The message to show when there is no input to put it next to: all the field messages, or the detail. */
    public String summary() {
        if (!fields.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (String message : fields.values()) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(message);
            }
            return sb.toString();
        }
        return detail == null ? "" : detail;
    }
}
