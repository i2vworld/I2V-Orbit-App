package com.organization.sso.mfa;

import com.organization.sso.common.Base32;
import com.organization.sso.common.HashUtils;
import com.organization.sso.config.SsoProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

@Service
public class TotpService {

    private final SsoProperties properties;

    public TotpService(SsoProperties properties) {
        this.properties = properties;
    }

    public String generateSecret() {
        return Base32.encode(HashUtils.randomBytes(20));
    }

    public String otpauthUri(String accountName, String secret) {
        String issuer = properties.getSecurity().getMfa().getIssuer();
        String label = urlEncode(issuer + ":" + accountName);
        return "otpauth://totp/" + label
                + "?secret=" + secret
                + "&issuer=" + urlEncode(issuer)
                + "&algorithm=SHA1&digits=6&period=" + properties.getSecurity().getMfa().getTimeStepSeconds();
    }

    public boolean verify(String secret, String code) {
        if (secret == null || code == null) {
            return false;
        }
        String normalized = code.replaceAll("\\s", "");
        if (!normalized.matches("\\d{6}")) {
            return false;
        }
        byte[] key;
        try {
            key = Base32.decode(secret);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        long timeStep = properties.getSecurity().getMfa().getTimeStepSeconds();
        long counter = System.currentTimeMillis() / 1000L / timeStep;
        int window = Math.max(0, properties.getSecurity().getMfa().getWindow());
        int supplied = Integer.parseInt(normalized);
        for (int offset = -window; offset <= window; offset++) {
            int expected = hotp(key, counter + offset);
            if (expected == supplied) {
                return true;
            }
        }
        return false;
    }

    private int hotp(byte[] key, long counter) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24)
                    | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8)
                    | (hash[offset + 3] & 0xff);
            return binary % 1_000_000;
        } catch (Exception ex) {
            throw new IllegalStateException("Could not compute TOTP", ex);
        }
    }

    private static String urlEncode(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name())
                    .replace("+", "%20");
        } catch (UnsupportedEncodingException ex) {
            throw new IllegalStateException("UTF-8 is not available", ex);
        }
    }
}
