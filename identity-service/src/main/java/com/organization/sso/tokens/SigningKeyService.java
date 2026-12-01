package com.organization.sso.tokens;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.organization.sso.audit.AuditService;
import com.organization.sso.common.HashUtils;
import com.organization.sso.config.SsoProperties;
import com.organization.sso.security.SecretCipher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SigningKeyService {

    private static final Logger log = LoggerFactory.getLogger(SigningKeyService.class);
    private static final String KEY_TYPE_RSA = "RSA";

    private final SigningKeyRepository repository;
    private final SecretCipher secretCipher;
    private final SsoProperties properties;
    private final AuditService auditService;
    private final Clock clock;

    public SigningKeyService(SigningKeyRepository repository,
                             SecretCipher secretCipher,
                             SsoProperties properties,
                             AuditService auditService,
                             Clock clock) {
        this.repository = repository;
        this.secretCipher = secretCipher;
        this.properties = properties;
        this.auditService = auditService;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void initialize() {
        List<SigningKeyMetadata> active = repository.findByStatusOrderByCreatedAtDesc(SigningKeyStatus.ACTIVE);
        if (active.isEmpty()) {
            SigningKeyMetadata created = generateActiveKey();
            log.info("Generated initial JWT signing key {}", created.getKeyId());
            return;
        }
        if (active.size() > 1) {
            for (int i = 1; i < active.size(); i++) {
                retire(active.get(i), now());
            }
        }
        SigningKeyMetadata current = active.get(0);
        int autoRotateDays = properties.getSecurity().getSigning().getAutoRotateDays();
        if (autoRotateDays > 0 && current.getCreatedAt().plusDays(autoRotateDays).isBefore(now())) {
            rotate(current.getKeyId());
        }
    }

    @Transactional
    public SigningKeyMetadata generateActiveKey() {
        try {
            int keySize = properties.getSecurity().getSigning().getRsaKeySize();
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(Math.max(2048, keySize));
            KeyPair keyPair = generator.generateKeyPair();
            String keyId = HashUtils.randomHex(12);
            String publicPem = pem("PUBLIC KEY", keyPair.getPublic().getEncoded());
            String privatePem = pem("PRIVATE KEY", keyPair.getPrivate().getEncoded());

            SigningKeyMetadata metadata = new SigningKeyMetadata();
            metadata.setKeyId(keyId);
            metadata.setKeyType(KEY_TYPE_RSA);
            metadata.setAlgorithm(properties.getSecurity().getSigning().getAlgorithm());
            metadata.setPublicKeyPem(publicPem);
            metadata.setEncryptedPrivateKey(secretCipher.encrypt(privatePem));
            metadata.setStatus(SigningKeyStatus.ACTIVE);
            metadata.setActivatedAt(now());
            return repository.save(metadata);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not generate a JWT signing key", ex);
        }
    }

    @Transactional
    public String rotate() {
        SigningKeyMetadata current = repository
                .findFirstByStatusOrderByCreatedAtDesc(SigningKeyStatus.ACTIVE)
                .orElse(null);
        return rotate(current == null ? null : current.getKeyId());
    }

    @Transactional
    public String rotate(String currentKeyId) {
        OffsetDateTime now = now();
        if (currentKeyId != null) {
            repository.findByKeyId(currentKeyId)
                    .filter(key -> key.getStatus() == SigningKeyStatus.ACTIVE)
                    .ifPresent(key -> retire(key, now));
        }
        SigningKeyMetadata created = generateActiveKey();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("newKeyId", created.getKeyId());
        details.put("retiredKeyId", currentKeyId);
        auditService.success("SIGNING_KEY_ROTATED", null, "system", "SIGNING_KEY",
                created.getKeyId(), null, details);
        log.info("Rotated JWT signing key. Active key is {}", created.getKeyId());
        return created.getKeyId();
    }

    @Transactional(readOnly = true)
    public String activeKeyId() {
        return repository.findFirstByStatusOrderByCreatedAtDesc(SigningKeyStatus.ACTIVE)
                .map(SigningKeyMetadata::getKeyId)
                .orElseThrow(() -> new IllegalStateException("No active JWT signing key is configured"));
    }

    @Transactional(readOnly = true)
    public JWKSet loadJwkSet() {
        List<SigningKeyStatus> statuses = List.of(SigningKeyStatus.ACTIVE, SigningKeyStatus.RETIRED);
        List<JWK> keys = new ArrayList<>();
        OffsetDateTime now = now();
        for (SigningKeyMetadata metadata : repository.findByStatusInOrderByCreatedAtAsc(statuses)) {
            if (metadata.getExpiresAt() != null && metadata.getExpiresAt().isBefore(now)) {
                continue;
            }
            try {
                RSAPublicKey publicKey = parsePublicKey(metadata.getPublicKeyPem());
                PrivateKey privateKey = parsePrivateKey(secretCipher.decrypt(metadata.getEncryptedPrivateKey()));
                RSAKey key = new RSAKey.Builder(publicKey)
                        .privateKey(privateKey)
                        .keyUse(KeyUse.SIGNATURE)
                        .algorithm(JWSAlgorithm.RS256)
                        .keyID(metadata.getKeyId())
                        .build();
                keys.add(key);
            } catch (RuntimeException ex) {
                log.error("Could not load signing key {}", metadata.getKeyId(), ex);
                if (metadata.getStatus() == SigningKeyStatus.ACTIVE) {
                    throw ex;
                }
            }
        }
        return new JWKSet(keys);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listMetadata() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (SigningKeyMetadata metadata : repository.findAllByOrderByCreatedAtDesc()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("keyId", metadata.getKeyId());
            item.put("algorithm", metadata.getAlgorithm());
            item.put("status", metadata.getStatus());
            item.put("createdAt", metadata.getCreatedAt());
            item.put("activatedAt", metadata.getActivatedAt());
            item.put("retiredAt", metadata.getRetiredAt());
            item.put("expiresAt", metadata.getExpiresAt());
            result.add(item);
        }
        return result;
    }

    @Scheduled(cron = "0 15 2 * * *")
    @Transactional
    public void maintenance() {
        OffsetDateTime now = now();
        for (SigningKeyMetadata metadata : repository.findAll()) {
            if (metadata.getStatus() == SigningKeyStatus.RETIRED
                    && metadata.getExpiresAt() != null
                    && metadata.getExpiresAt().isBefore(now)) {
                metadata.setStatus(SigningKeyStatus.REVOKED);
                if (metadata.getRetiredAt() == null) {
                    metadata.setRetiredAt(now);
                }
                repository.save(metadata);
            }
        }
        int autoRotateDays = properties.getSecurity().getSigning().getAutoRotateDays();
        repository.findFirstByStatusOrderByCreatedAtDesc(SigningKeyStatus.ACTIVE)
                .filter(key -> autoRotateDays > 0
                        && key.getCreatedAt().plusDays(autoRotateDays).isBefore(now))
                .ifPresent(key -> rotate(key.getKeyId()));
    }

    private void retire(SigningKeyMetadata key, OffsetDateTime now) {
        key.setStatus(SigningKeyStatus.RETIRED);
        key.setRetiredAt(now);
        key.setExpiresAt(now.plusDays(properties.getSecurity().getSigning().getRetentionDays()));
        repository.save(key);
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock.withZone(ZoneOffset.UTC));
    }

    private static String pem(String type, byte[] encoded) {
        String base64 = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(encoded);
        return "-----BEGIN " + type + "-----\n" + base64 + "\n-----END " + type + "-----";
    }

    private static RSAPublicKey parsePublicKey(String pem) {
        try {
            String base64 = stripPem(pem);
            KeyFactory factory = KeyFactory.getInstance("RSA");
            return (RSAPublicKey) factory.generatePublic(
                    new X509EncodedKeySpec(Base64.getDecoder().decode(base64)));
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid public signing key", ex);
        }
    }

    private static PrivateKey parsePrivateKey(String pem) {
        try {
            String base64 = stripPem(pem);
            KeyFactory factory = KeyFactory.getInstance("RSA");
            return factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid private signing key", ex);
        }
    }

    private static String stripPem(String pem) {
        return pem.replaceAll("-----BEGIN [A-Z ]+-----", "")
                .replaceAll("-----END [A-Z ]+-----", "")
                .replaceAll("\\s", "");
    }
}
