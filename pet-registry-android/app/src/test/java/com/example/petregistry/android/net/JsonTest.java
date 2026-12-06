package com.example.petregistry.android.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.petregistry.android.model.Dto;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** The app must read and write the JSON of the server exactly (dates without a time zone, enums as text). */
public class JsonTest {

    @Test
    public void reservationFromServerJson() {
        String json = "{\"id\":1,\"status\":\"PENDING\",\"start\":\"2026-12-09T10:00:00\",\"end\":\"2026-12-09T11:00:00\","
                + "\"price\":15.00,\"ownerId\":7,\"ownerName\":\"Anna Kazlauskienė\",\"petId\":1,\"petName\":\"Reksas\","
                + "\"serviceId\":1,\"serviceTitle\":\"Šunų vedžiojimas\",\"companyId\":1,\"caretakerId\":null,"
                + "\"caretakerName\":null,\"createdAt\":\"2026-12-06T21:58:53\"}";
        Dto.Reservation r = Json.gson().fromJson(json, Dto.Reservation.class);
        assertEquals(Dto.ReservationStatus.PENDING, r.status);
        assertEquals(LocalDateTime.of(2026, 12, 9, 10, 0), r.start);
        assertEquals(LocalDateTime.of(2026, 12, 9, 11, 0), r.end);
        assertEquals(0, r.price.compareTo(new java.math.BigDecimal("15")));
        assertNull(r.caretakerId);
        assertEquals("Anna Kazlauskienė", r.ownerName);
    }

    @Test
    public void requestWritesDateTimeWithSeconds() {
        Dto.ReservationRequest body = new Dto.ReservationRequest();
        body.petId = 1;
        body.serviceId = 2;
        body.start = LocalDateTime.of(2027, 3, 15, 10, 0);
        String json = Json.gson().toJson(body);
        // LocalDateTime.toString() would give "2027-03-15T10:00": the server wants the full form
        assertTrue(json, json.contains("\"start\":\"2027-03-15T10:00:00\""));
        assertTrue(json, json.contains("\"petId\":1"));
        assertTrue(json, !json.contains("caretakerId"));        // null is not sent
    }

    @Test
    public void petDatesAndWeight() {
        String json = "{\"id\":1,\"ownerId\":7,\"ownerName\":\"A\",\"name\":\"Reksas\",\"species\":\"DOG\",\"size\":\"LARGE\","
                + "\"birthDate\":\"2019-04-12\",\"weightKg\":32.50,\"notes\":null,\"photoPath\":null}";
        Dto.Pet pet = Json.gson().fromJson(json, Dto.Pet.class);
        assertEquals(LocalDate.of(2019, 4, 12), pet.birthDate);
        assertEquals(Dto.PetSize.LARGE, pet.size);
        assertEquals("32.50", pet.weightKg.toPlainString());

        Dto.PetRequest request = new Dto.PetRequest();
        request.name = "Murka";
        request.species = Dto.Species.CAT;
        request.birthDate = LocalDate.of(2021, 8, 3);
        String out = Json.gson().toJson(request);
        assertTrue(out, out.contains("\"birthDate\":\"2021-08-03\""));
        assertTrue(out, out.contains("\"species\":\"CAT\""));
    }

    @Test
    public void calendarTimesAndNullDay() {
        String json = "{\"caretakerId\":4,\"maxConcurrentAnimals\":2,\"usesDefaultHours\":false,"
                + "\"workHours\":[{\"dayOfWeek\":1,\"startTime\":\"09:00:00\",\"endTime\":\"18:00:00\"}],"
                + "\"breaks\":[{\"dayOfWeek\":null,\"startTime\":\"13:00:00\",\"endTime\":\"14:00:00\"}],\"timeOff\":[]}";
        Dto.Calendar c = Json.gson().fromJson(json, Dto.Calendar.class);
        assertEquals(2, c.maxConcurrentAnimals);
        assertEquals(LocalTime.of(9, 0), c.workHours.get(0).startTime);
        assertNull(c.breaks.get(0).dayOfWeek);
        assertEquals(LocalTime.of(14, 0), c.breaks.get(0).endTime);

        Dto.WorkHoursRequest request = new Dto.WorkHoursRequest();
        request.items.add(new Dto.WorkHoursItem(2, LocalTime.of(8, 30), LocalTime.of(17, 0)));
        String out = Json.gson().toJson(request);
        assertTrue(out, out.contains("\"startTime\":\"08:30:00\""));
        assertTrue(out, out.contains("\"items\""));
    }

    @Test
    public void commentTreeIsRecursive() {
        String json = "[{\"id\":1,\"authorName\":\"A\",\"body\":\"top\",\"removed\":false,\"mine\":true,\"replies\":["
                + "{\"id\":2,\"parentId\":1,\"authorName\":\"B\",\"body\":\"reply\",\"removed\":false,\"mine\":false,\"replies\":["
                + "{\"id\":3,\"parentId\":2,\"authorName\":null,\"body\":null,\"removed\":true,\"mine\":false,\"replies\":[]}]}]}]";
        Dto.Comment[] tree = Json.gson().fromJson(json, Dto.Comment[].class);
        assertEquals(1, tree.length);
        Dto.Comment third = tree[0].replies.get(0).replies.get(0);
        assertEquals(Integer.valueOf(3), third.id);
        assertTrue(third.removed);
        assertNull(third.body);
    }

    @Test
    public void unknownEnumValueDoesNotCrash() {
        Dto.Reservation r = Json.gson().fromJson("{\"status\":\"SOMETHING_NEW\"}", Dto.Reservation.class);
        assertNotNull(r);
        assertNull(r.status);
    }

    @Test
    public void loginResponse() {
        String json = "{\"id\":7,\"role\":\"PET_OWNER\",\"fullName\":\"Anna\",\"companyId\":null,\"token\":\"abc\",\"expiresInHours\":12}";
        Dto.LoginResponse login = Json.gson().fromJson(json, Dto.LoginResponse.class);
        assertEquals(Dto.Role.PET_OWNER, login.role);
        assertEquals("abc", login.token);
        assertEquals(12, login.expiresInHours);
    }
}
