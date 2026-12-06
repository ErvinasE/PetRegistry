package com.example.petregistry.android;

import com.example.petregistry.android.model.Dto;
import com.example.petregistry.android.net.ApiClient;
import com.example.petregistry.android.net.ApiService;

import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import retrofit2.Call;
import retrofit2.Response;

/**
 * Talks to the TEST api directly (no screens) to prepare data for a UI test, for example "a PENDING reservation
 * of Anna". The calls are synchronous (execute()), which is fine on the test thread.
 * The test API runs on the PC at port 8081 with the separate database pet_registry_androidtest:
 * the emulator reaches it as localhost:8081 through "adb reverse tcp:8081 tcp:8081". The user's real data (port 8080) is never touched.
 */
public final class Rest {

    public static final String BASE = "http://localhost:8081/";
    public static final String PASSWORD = "Slaptazodis1";

    public final ApiService api;
    public final Dto.LoginResponse me;
    private final String token;

    private Rest(String token, Dto.LoginResponse me) {
        this.token = token;
        this.me = me;
        this.api = new ApiClient(BASE, () -> this.token, null, Runnable::run, false).api();
    }

    public static Rest login(String username, String password) throws IOException {
        ApiService anonymous = new ApiClient(BASE, () -> null, null, Runnable::run, false).api();
        Dto.LoginResponse login = ok(anonymous.login(new Dto.LoginRequest(username, password)));
        return new Rest(login.token, login);
    }

    public static Rest login(String username) throws IOException {
        return login(username, PASSWORD);
    }

    public static <T> T ok(Call<T> call) throws IOException {
        Response<T> response = call.execute();
        if (!response.isSuccessful()) {
            String body = response.errorBody() == null ? "" : response.errorBody().string();
            throw new AssertionError("REST " + call.request().method() + " " + call.request().url()
                    + " -> " + response.code() + " " + body);
        }
        return response.body();
    }

    /** The first free time of a service on the first working day (Monday-Friday) that has one, from "fromDays" days ahead. */
    public Dto.FreeSlot firstFreeSlot(int serviceId, Integer caretakerId, int fromDays) throws IOException {
        LocalDate day = LocalDate.now().plusDays(fromDays);
        for (int i = 0; i < 60; i++, day = day.plusDays(1)) {
            if (day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            List<Dto.FreeSlot> slots = ok(api.availability(serviceId, day.toString(), caretakerId));
            if (!slots.isEmpty()) {
                return slots.get(0);
            }
        }
        throw new AssertionError("no free slot found for service " + serviceId);
    }

    /** Anna (owner) books Reksas (pet 1, a dog) for the service: a new PENDING reservation. */
    public Dto.Reservation book(int petId, int serviceId, Integer caretakerId, int fromDays) throws IOException {
        Dto.FreeSlot slot = firstFreeSlot(serviceId, caretakerId, fromDays);
        Dto.ReservationRequest body = new Dto.ReservationRequest();
        body.petId = petId;
        body.serviceId = serviceId;
        body.caretakerId = caretakerId;
        body.start = slot.start;
        return ok(api.book(body));
    }

    public Dto.Reservation setStatus(int reservationId, Dto.ReservationStatus to) throws IOException {
        return ok(api.changeStatus(reservationId, to));
    }
}
