package com.example.petregistry.android.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The error shape of the server (ProblemDetail) turned into one ApiError. */
public class ApiErrorTest {

    @Test
    public void parsesFieldsAndDetail() {
        String body = "{\"status\":400,\"title\":\"Bad Request\",\"detail\":\"Neteisingi duomenys\","
                + "\"fields\":{\"petId\":\"Šis gyvūnas nepriklauso šeimininkui\",\"start\":\"Pradžia turi būti ateityje\"}}";
        ApiError e = ApiError.parse(400, body);
        assertEquals(400, e.status);
        assertEquals("Neteisingi duomenys", e.detail);
        assertEquals("Šis gyvūnas nepriklauso šeimininkui", e.fields.get("petId"));
        assertEquals(2, e.fields.size());
        // with fields, the summary shows the field messages (more useful than the general "wrong data")
        assertTrue(e.summary().contains("Pradžia turi būti ateityje"));
        assertFalse(e.isNetwork());
    }

    @Test
    public void detailOnly() {
        ApiError e = ApiError.parse(409, "{\"status\":409,\"detail\":\"Laikas užimtas\"}");
        assertEquals(409, e.status);
        assertTrue(e.fields.isEmpty());
        assertEquals("Laikas užimtas", e.summary());
    }

    @Test
    public void bodyIsNotJson() {
        ApiError e = ApiError.parse(500, "<html>boom</html>");
        assertEquals(500, e.status);
        assertEquals("", e.summary());
    }

    @Test
    public void emptyBodyAndNull() {
        assertEquals("", ApiError.parse(404, "").summary());
        assertEquals("", ApiError.parse(404, null).summary());
    }

    @Test
    public void networkAndUnauthorized() {
        assertTrue(ApiError.network("timeout").isNetwork());
        assertTrue(ApiError.parse(401, "{}").isUnauthorized());
    }
}
