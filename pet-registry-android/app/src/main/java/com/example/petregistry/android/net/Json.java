package com.example.petregistry.android.net;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * One Gson object for the whole app.
 * <p>
 * The server sends dates as text without a time zone: "2027-03-15T10:00:00", "2027-03-15", "09:00:00".
 * Gson does not know the java.time classes, so we teach it with a small serializer (Java -> JSON)
 * and deserializer (JSON -> Java) for each of the three types.
 * Seconds are always written, because the formatter ISO_LOCAL_DATE_TIME writes them
 * (LocalDateTime.toString() would drop ":00" and the server prefers the full form).
 */
public final class Json {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>) (value, type, ctx) ->
                            value == null ? JsonNull.INSTANCE
                                    : new JsonPrimitive(DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(value)))
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>) (json, type, ctx) ->
                            json == null || json.isJsonNull() ? null : LocalDateTime.parse(json.getAsString()))
            .registerTypeAdapter(LocalDate.class,
                    (JsonSerializer<LocalDate>) (value, type, ctx) ->
                            value == null ? JsonNull.INSTANCE : new JsonPrimitive(value.toString()))
            .registerTypeAdapter(LocalDate.class,
                    (JsonDeserializer<LocalDate>) (json, type, ctx) ->
                            json == null || json.isJsonNull() ? null : LocalDate.parse(json.getAsString()))
            .registerTypeAdapter(LocalTime.class,
                    (JsonSerializer<LocalTime>) (value, type, ctx) ->
                            value == null ? JsonNull.INSTANCE
                                    : new JsonPrimitive(DateTimeFormatter.ISO_LOCAL_TIME.format(value)))
            .registerTypeAdapter(LocalTime.class,
                    (JsonDeserializer<LocalTime>) (json, type, ctx) ->
                            json == null || json.isJsonNull() ? null : LocalTime.parse(json.getAsString()))
            .create();

    private Json() {
    }

    public static Gson gson() {
        return GSON;
    }
}
