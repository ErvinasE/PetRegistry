package com.example.petregistryapi.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

// Makes and checks login tokens. A token is  base64(userId:expiresAt) + "." + base64(signature).
// The signature is an HMAC-SHA256 made with a secret only the server knows, so a client can't change the user id.
// The token does NOT carry the role: the role is read from the database on every request.
@Component
public class TokenService {

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] secret;
    private final long hours;

    // No secret in application.properties -> a random one is made at start. Tokens then stop working after a restart.
    public TokenService(@Value("${app.security.token-secret:}") String secret,
                        @Value("${app.security.token-hours:12}") long hours) {
        if (secret.isBlank()) {
            this.secret = new byte[32];
            new SecureRandom().nextBytes(this.secret);
        } else {
            this.secret = secret.getBytes(StandardCharsets.UTF_8);
        }
        this.hours = hours;
    }

    public long getHours() {
        return hours;
    }

    public String issue(int userId) {
        long expiresAt = Instant.now().plusSeconds(hours * 3600).getEpochSecond();
        String payload = ENCODER.encodeToString((userId + ":" + expiresAt).getBytes(StandardCharsets.UTF_8));
        return payload + "." + ENCODER.encodeToString(sign(payload));
    }

    // The user id inside a good, not expired token. Anything wrong -> empty.
    public Optional<Integer> verify(String token) {
        try {
            int dot = token.indexOf('.');
            if (dot < 0) {
                return Optional.empty();
            }
            String payload = token.substring(0, dot);
            byte[] signature = DECODER.decode(token.substring(dot + 1));
            // isEqual takes the same time for any input, so the check can't be timed to guess the signature
            if (!MessageDigest.isEqual(sign(payload), signature)) {
                return Optional.empty();
            }
            String[] parts = new String(DECODER.decode(payload), StandardCharsets.UTF_8).split(":");
            if (Long.parseLong(parts[1]) < Instant.now().getEpochSecond()) {
                return Optional.empty();
            }
            return Optional.of(Integer.parseInt(parts[0]));
        } catch (RuntimeException e) {     // bad base64, bad numbers...
            return Optional.empty();
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
