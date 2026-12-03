package com.attendance.management.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "test-only-jwt-signing-key-with-more-than-32-bytes";

    @Test
    void issuedTokenValidatesAndSignatureTamperingIsRejected() {
        JwtService service = new JwtService(new ObjectMapper(), TEST_SECRET, 3_600_000L, true);
        long expiresAt = service.expiresAtEpochMillis();
        String token = service.issueToken("user-1", "Admin", "Admin", expiresAt);

        assertThat(service.isValid(token)).isTrue();

        int payloadStart = token.indexOf('.') + 1;
        String tampered = token.substring(0, payloadStart)
                + (token.charAt(payloadStart) == 'a' ? 'b' : 'a')
                + token.substring(payloadStart + 1);
        assertThat(service.isValid(tampered)).isFalse();
    }

    @Test
    void roleIsReadFromIssuedToken() {
        JwtService service = new JwtService(new ObjectMapper(), TEST_SECRET, 3_600_000L, true);
        String token = service.issueToken("user-1", "I00387", "Head Office",
                service.expiresAtEpochMillis());

        assertThat(service.roleOf(token)).isEqualTo("Head Office");
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService service = new JwtService(new ObjectMapper(), TEST_SECRET, 3_600_000L, true);
        String token = service.issueToken(
                "user-1", "Admin", "Admin", System.currentTimeMillis() - 1_000L);

        assertThat(service.isValid(token)).isFalse();
    }

    @Test
    void tokenIssuingRequiresAConfiguredSigningSecret() {
        JwtService service = new JwtService(new ObjectMapper(), "", 3_600_000L, true);

        assertThat(service.isConfigured()).isFalse();
        assertThat(service.isValid("not-a-token")).isFalse();
    }
}
