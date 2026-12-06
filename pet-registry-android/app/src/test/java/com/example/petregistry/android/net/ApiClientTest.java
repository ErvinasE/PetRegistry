package com.example.petregistry.android.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.petregistry.android.model.Dto;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import retrofit2.Call;

/**
 * ApiClient + ApiService against a fake server (MockWebServer): we check what the app SENDS (path, header, body)
 * and what it does with the ANSWER (parse, error, 401), without a real API and without an emulator.
 */
public class ApiClientTest {

    private MockWebServer server;
    private String token;
    private final AtomicInteger unauthorized = new AtomicInteger();
    private ApiClient client;

    @Before
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        token = null;
        unauthorized.set(0);
        client = new ApiClient(server.url("/").toString(), () -> token, unauthorized::incrementAndGet,
                Runnable::run, false);
    }

    @After
    public void tearDown() throws IOException {
        server.shutdown();
    }

    /** Sends the call and waits (max 5 s) for the callback. Returns [result, error]. */
    private <T> Object[] run(Call<T> call) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<ApiError> error = new AtomicReference<>();
        client.call(call, new ApiCallback<T>() {
            @Override
            public void onSuccess(T r) {
                result.set(r);
                done.countDown();
            }

            @Override
            public void onError(ApiError e) {
                error.set(e);
                done.countDown();
            }
        });
        assertTrue("no answer in 5 s", done.await(5, TimeUnit.SECONDS));
        return new Object[]{result.get(), error.get()};
    }

    private static MockResponse json(int code, String body) {
        return new MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body);
    }

    @Test
    public void sendsBearerTokenWhenLoggedIn() throws Exception {
        token = "abc123";
        server.enqueue(json(200, "[]"));
        run(client.api().pets());
        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/api/pets", request.getPath());
        assertEquals("Bearer abc123", request.getHeader("Authorization"));
    }

    @Test
    public void noHeaderWithoutToken() throws Exception {
        server.enqueue(json(200, "{\"status\":\"UP\"}"));
        Object[] answer = run(client.api().health());
        RecordedRequest request = server.takeRequest();
        assertNull(request.getHeader("Authorization"));
        assertEquals("/api/health", request.getPath());
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) answer[0];
        assertEquals("UP", map.get("status"));
    }

    @Test
    public void loginSendsJsonBodyAndParsesAnswer() throws Exception {
        server.enqueue(json(200, "{\"id\":7,\"role\":\"PET_OWNER\",\"fullName\":\"Anna\",\"companyId\":null,"
                + "\"token\":\"tok\",\"expiresInHours\":12}"));
        Object[] answer = run(client.api().login(new Dto.LoginRequest("anna", "Slaptazodis1")));
        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/api/auth/login", request.getPath());
        String body = request.getBody().readUtf8();
        assertTrue(body, body.contains("\"username\":\"anna\""));
        assertTrue(body, body.contains("\"password\":\"Slaptazodis1\""));
        assertTrue(request.getHeader("Content-Type").startsWith("application/json"));
        Dto.LoginResponse login = (Dto.LoginResponse) answer[0];
        assertEquals(Dto.Role.PET_OWNER, login.role);
        assertEquals("tok", login.token);
    }

    @Test
    public void error400GivesFieldsAndNoUnauthorizedSignal() throws Exception {
        token = "abc";
        server.enqueue(json(400, "{\"status\":400,\"detail\":\"Neteisingi duomenys\",\"fields\":{\"petId\":\"Pasirinkite gyvūną\"}}"));
        Dto.ReservationRequest body = new Dto.ReservationRequest();
        Object[] answer = run(client.api().book(body));
        ApiError error = (ApiError) answer[1];
        assertNotNull(error);
        assertEquals(400, error.status);
        assertEquals("Pasirinkite gyvūną", error.fields.get("petId"));
        assertEquals(0, unauthorized.get());
    }

    @Test
    public void error401WithTokenTellsTheApp() throws Exception {
        token = "expired";
        server.enqueue(json(401, "{\"status\":401,\"detail\":\"Reikia prisijungti\"}"));
        Object[] answer = run(client.api().pets());
        assertEquals(401, ((ApiError) answer[1]).status);
        assertEquals(1, unauthorized.get());
    }

    @Test
    public void error401OnLoginIsJustAnError() throws Exception {
        // wrong password: there was no token, so the app must NOT think "my login expired"
        server.enqueue(json(401, "{\"status\":401,\"detail\":\"Neteisingas vardas arba slaptažodis\"}"));
        Object[] answer = run(client.api().login(new Dto.LoginRequest("anna", "bad")));
        assertEquals("Neteisingas vardas arba slaptažodis", ((ApiError) answer[1]).summary());
        assertEquals(0, unauthorized.get());
    }

    @Test
    public void serverDownIsANetworkError() throws Exception {
        server.shutdown();
        Object[] answer = run(client.api().pets());
        ApiError error = (ApiError) answer[1];
        assertNotNull(error);
        assertTrue(error.isNetwork());
    }

    @Test
    public void searchSendsOnlyTheSetFilters() throws Exception {
        server.enqueue(json(200, "[]"));
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("type", "DOG_WALKING");
        filters.put("city", "Vilnius");
        filters.put("sort", "price");
        run(client.api().services(filters));
        String path = server.takeRequest().getPath();
        assertTrue(path, path.startsWith("/api/services?"));
        assertTrue(path, path.contains("type=DOG_WALKING"));
        assertTrue(path, path.contains("city=Vilnius"));
        assertTrue(path, path.contains("sort=price"));
        assertTrue(path, !path.contains("minPrice"));
    }

    @Test
    public void availabilityQuery() throws Exception {
        server.enqueue(json(200, "[{\"start\":\"2027-03-15T09:00:00\",\"end\":\"2027-03-15T10:00:00\",\"caretakerIds\":[4]}]"));
        Object[] answer = run(client.api().availability(1, "2027-03-15", null));
        String path = server.takeRequest().getPath();
        assertEquals("/api/services/1/availability?date=2027-03-15", path);
        @SuppressWarnings("unchecked")
        List<Dto.FreeSlot> slots = (List<Dto.FreeSlot>) answer[0];
        assertEquals(1, slots.size());
        assertEquals(java.time.LocalDateTime.of(2027, 3, 15, 9, 0), slots.get(0).start);
        assertEquals(Integer.valueOf(4), slots.get(0).caretakerIds.get(0));
    }

    @Test
    public void statusChangeUsesPatchWithQuery() throws Exception {
        server.enqueue(json(200, "{\"id\":5,\"status\":\"CONFIRMED\"}"));
        Object[] answer = run(client.api().changeStatus(5, Dto.ReservationStatus.CONFIRMED));
        RecordedRequest request = server.takeRequest();
        assertEquals("PATCH", request.getMethod());
        assertEquals("/api/reservations/5/status?to=CONFIRMED", request.getPath());
        assertEquals(Dto.ReservationStatus.CONFIRMED, ((Dto.Reservation) answer[0]).status);
    }

    @Test
    public void deleteWithNoContent() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(204));
        Object[] answer = run(client.api().deletePet(3));
        assertNull(answer[1]);
        RecordedRequest request = server.takeRequest();
        assertEquals("DELETE", request.getMethod());
        assertEquals("/api/pets/3", request.getPath());
    }

    @Test
    public void conflictMessageIsKept() throws Exception {
        server.enqueue(json(409, "{\"status\":409,\"detail\":\"Šio laiko rezervuoti negalima\"}"));
        Object[] answer = run(client.api().deletePet(3));
        ApiError error = (ApiError) answer[1];
        assertEquals(409, error.status);
        assertEquals("Šio laiko rezervuoti negalima", error.summary());
    }

    @Test
    public void photoIsUploadedAsMultipartPartNamedFile() throws Exception {
        token = "t";
        server.enqueue(json(201, "{\"id\":9,\"reservationId\":2,\"url\":\"/api/photos/9\",\"originalName\":\"photo.jpg\"}"));
        RequestBody body = RequestBody.create(new byte[]{1, 2, 3, 4}, MediaType.parse("image/jpeg"));
        MultipartBody.Part part = MultipartBody.Part.createFormData("file", "photo.jpg", body);
        Object[] answer = run(client.api().uploadPhoto(2, part));
        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/api/reservations/2/photos", request.getPath());
        assertTrue(request.getHeader("Content-Type").startsWith("multipart/form-data"));
        String raw = request.getBody().readUtf8();
        assertTrue(raw, raw.contains("name=\"file\""));
        assertTrue(raw, raw.contains("filename=\"photo.jpg\""));
        assertEquals("/api/photos/9", ((Dto.Photo) answer[0]).url);
    }

    @Test
    public void messageEditAndCommentReplyBodies() throws Exception {
        server.enqueue(json(201, "{\"id\":1,\"replies\":[]}"));
        run(client.api().addCaretakerComment(4, new Dto.CommentRequest("Sveiki", 12)));
        RecordedRequest request = server.takeRequest();
        assertEquals("/api/caretakers/4/comments", request.getPath());
        String body = request.getBody().readUtf8();
        assertTrue(body, body.contains("\"parentId\":12"));
        assertTrue(body, body.contains("\"body\":\"Sveiki\""));
    }

    @Test
    public void capacityAndTimeOffPaths() throws Exception {
        server.enqueue(json(200, "{\"caretakerId\":4,\"maxConcurrentAnimals\":3,\"usesDefaultHours\":false,\"workHours\":[],\"breaks\":[],\"timeOff\":[]}"));
        run(client.api().setCapacity(4, 3));
        assertEquals("/api/caretakers/4/capacity?value=3", server.takeRequest().getPath());

        server.enqueue(json(201, "{\"id\":1,\"kind\":\"VACATION\",\"from\":\"2027-05-01T08:00:00\",\"to\":\"2027-05-08T08:00:00\"}"));
        Dto.TimeOffRequest request = new Dto.TimeOffRequest();
        request.from = java.time.LocalDateTime.of(2027, 5, 1, 8, 0);
        request.to = java.time.LocalDateTime.of(2027, 5, 8, 8, 0);
        request.kind = Dto.TimeOffKind.VACATION;
        run(client.api().addTimeOff(4, request));
        RecordedRequest recorded = server.takeRequest();
        assertEquals("/api/caretakers/4/time-off", recorded.getPath());
        String body = recorded.getBody().readUtf8();
        assertTrue(body, body.contains("\"from\":\"2027-05-01T08:00:00\""));
        assertTrue(body, body.contains("\"kind\":\"VACATION\""));
    }
}
