package com.organization.sso.security;

import com.organization.sso.config.SsoProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class SecretCipher {

    private static final Logger log = LoggerFactory.getLogger(SecretCipher.class);
    private static final byte[] AAD = "sso-secret-v1".getBytes(StandardCharsets.UTF_8);
    private static final int GCM_TAG_BITS = 128;
    private static final int IV_BYTES = 12;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public SecretCipher(SsoProperties properties) {
        this.key = new SecretKeySpec(resolveKey(properties), "AES");
    }

    public String encrypt(String plaintext) {
        if (plaintext == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            cipher.updateAAD(AAD);
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not encrypt sensitive value", ex);
        }
    }

    public String decrypt(String encoded) {
        if (encoded == null) {
            return null;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(encoded);
            byte[] iv = new byte[IV_BYTES];
            System.arraycopy(combined, 0, iv, 0, IV_BYTES);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            cipher.updateAAD(AAD);
            byte[] plaintext = cipher.doFinal(combined, IV_BYTES, combined.length - IV_BYTES);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not decrypt sensitive value", ex);
        }
    }

    private byte[] resolveKey(SsoProperties properties) {
        String configured = properties.getSecurity().getSecrets().getMasterKey();
        if (configured != null && !configured.isBlank()) {
            if (configured.length() < 32) {
                throw new IllegalStateException(
                        "SSO_SECRETS_MASTER_KEY must contain at least 32 characters of entropy.");
            }
            return sha256(configured);
        }
        Path path = Path.of(properties.getSecurity().getSecrets().getLocalKeyFile());
        try {
            if (!Files.exists(path)) {
                Path parent = path.toAbsolutePath().getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                byte[] generated = new byte[32];
                random.nextBytes(generated);
                Files.writeString(path, Base64.getEncoder().encodeToString(generated),
                        StandardCharsets.UTF_8);
                try {
                    java.util.Set<java.nio.file.attribute.PosixFilePermission> permissions =
                            java.util.Set.of(
                                    java.nio.file.attribute.PosixFilePermission.OWNER_READ,
                                    java.nio.file.attribute.PosixFilePermission.OWNER_WRITE);
                    Files.setPosixFilePermissions(path, permissions);
                } catch (UnsupportedOperationException | IOException ignored) {
                    // Windows file-system: ACLs are managed by the host.
                }
                log.warn("SSO_SECRETS_MASTER_KEY is not set. Generated a local development key at {}. "
                        + "Set SSO_SECRETS_MASTER_KEY in production and back up this file with the database.",
                        path.toAbsolutePath());
            }
            String base64 = Files.readString(path, StandardCharsets.UTF_8).trim();
            byte[] decoded = Base64.getDecoder().decode(base64);
            if (decoded.length < 32) {
                throw new IllegalStateException("Local master key file is invalid: " + path);
            }
            return sha256(base64);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read the local master key file", ex);
        }
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
