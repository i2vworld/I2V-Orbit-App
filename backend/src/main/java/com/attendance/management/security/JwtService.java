package com.attendance.management.security;

import com.attendance.management.exception.AuthenticationConfigurationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/** Issues and validates short-lived HS256 bearer tokens for the workspace APIs. */
@Service
public class JwtService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String JWT_HEADER = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final ObjectMapper objectMapper;
    private final byte[] signingKey;
    private final long ttlMillis;
    private final boolean enforcementEnabled;

    public JwtService(
            ObjectMapper objectMapper,
            @Value("${app.auth.jwt.secret:}") String secret,
            @Value("${app.auth.jwt.ttl-ms:14400000}") long ttlMillis,
            @Value("${app.auth.jwt.enforce:true}") boolean enforcementEnabled) {
        this.objectMapper = objectMapper;
        this.signingKey = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        this.ttlMillis = Math.max(ttlMillis, 60_000L);
        this.enforcementEnabled = enforcementEnabled;
    }

    public boolean isConfigured() {
        return signingKey.length >= 32;
    }

    public boolean isEnforcementEnabled() {
        return enforcementEnabled;
    }

    public long expiresAtEpochMillis() {
        ensureConfigured();
        return System.currentTimeMillis() + ttlMillis;
    }

    public String issueToken(String id, String username, String role, long expiresAtMillis) {
        ensureConfigured();
        long issuedAtSeconds = Instant.now().getEpochSecond();
        long expiresAtSeconds = expiresAtMillis / 1000;

        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", username);
        claims.put("uid", id);
        claims.put("role", role);
        claims.put("iat", issuedAtSeconds);
        claims.put("exp", expiresAtSeconds);

        String header = ENCODER.encodeToString(JWT_HEADER.getBytes(StandardCharsets.UTF_8));
        String payload = ENCODER.encodeToString(toJson(claims));
        String content = header + "." + payload;
        return content + "." + ENCODER.encodeToString(sign(content));
    }

    public boolean isValid(String token) {
        if (!isConfigured() || token == null || token.isBlank()) {
            return false;
        }
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return false;
            }

            Map<String, Object> header = readJson(DECODER.decode(parts[0]));
            if (!"HS256".equals(header.get("alg"))) {
                return false;
            }

            byte[] suppliedSignature = DECODER.decode(parts[2]);
            byte[] expectedSignature = sign(parts[0] + "." + parts[1]);
            if (!MessageDigest.isEqual(expectedSignature, suppliedSignature)) {
                return false;
            }

            Map<String, Object> claims = readJson(DECODER.decode(parts[1]));
            Object subject = claims.get("sub");
            Object userId = claims.get("uid");
            Object expiry = claims.get("exp");
            if (!(subject instanceof String username) || username.isBlank()
                    || !(userId instanceof String id) || id.isBlank()
                    || !(expiry instanceof Number expiresAt)) {
                return false;
            }

            return expiresAt.longValue() > Instant.now().getEpochSecond();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /**
     * Reads the role claim from an already-validated token. Callers must run
     * {@link #isValid(String)} first.
     */
    public String roleOf(String token) {
        if (!isConfigured() || token == null || token.isBlank()) {
            return null;
        }
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return null;
            }
            Object role = readJson(DECODER.decode(parts[1])).get("role");
            return role instanceof String value && !value.isBlank() ? value : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** Reads the subject (employee UserName) from a validated token. */
    public String subjectOf(String token) {
        if (!isConfigured() || token == null || token.isBlank()) {
            return null;
        }
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return null;
            }
            Object subject = readJson(DECODER.decode(parts[1])).get("sub");
            return subject instanceof String value && !value.isBlank() ? value : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public void ensureConfigured() {
        if (!isConfigured()) {
            throw new AuthenticationConfigurationException();
        }
    }

    private byte[] sign(String input) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(signingKey, HMAC_ALGORITHM));
            return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException("Could not sign the authentication token.", ex);
        }
    }

    private byte[] toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsBytes(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize authentication claims.", ex);
        }
    }

    private Map<String, Object> readJson(byte[] value) {
        try {
            return objectMapper.readValue(value, new TypeReference<>() { });
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid token JSON.", ex);
        }
    }

}
