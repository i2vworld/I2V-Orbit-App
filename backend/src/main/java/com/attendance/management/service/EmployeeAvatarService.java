package com.attendance.management.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves the signed-in employee's profile photo.
 *
 * <p>Priority: dbo.UserDetails.UserDP, then the employee's KYC record photo
 * from the KYC employee API (matched by mobile, email or full name). The raw
 * KYC storage URL is never sent to the browser; the frontend receives image
 * bytes through the authenticated /api/auth/avatar proxy.</p>
 */
@Service
public class EmployeeAvatarService {

    public static final String AVATAR_ENDPOINT = "/api/auth/avatar";

    private static final Logger log = LoggerFactory.getLogger(EmployeeAvatarService.class);
    private static final int MAX_DATA_URL_LENGTH = 4_000_000;
    private static final int MAX_IMAGE_BYTES = 6_000_000;
    private static final long INDEX_TTL_MS = 10 * 60 * 1000L;
    private static final long INDEX_ERROR_TTL_MS = 60 * 1000L;
    private static final long PHOTO_URL_TTL_MS = 30 * 60 * 1000L;
    private static final long IMAGE_TTL_MS = 15 * 60 * 1000L;
    private static final int MAX_IMAGE_CACHE_ENTRIES = 256;

    private final JdbcTemplate jdbc;
    private final RestClient restClient;
    private final String kycBaseUrl;

    private volatile KycIndex kycIndex;
    private final Map<Long, PhotoUrlCache> photoUrlCache = new ConcurrentHashMap<>();
    private final Map<String, ImageCache> imageCache = new ConcurrentHashMap<>();

    public EmployeeAvatarService(
            JdbcTemplate jdbc,
            @Value("${app.kyc.base-url:https://i2vkycappblob-bnhncuh6avc6csdz.southindia-01.azurewebsites.net}")
            String kycBaseUrl) {
        this.jdbc = jdbc;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(3000);
        requestFactory.setReadTimeout(7000);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
        this.kycBaseUrl = trimTrailingSlash(kycBaseUrl);
    }

    public AvatarImage loadAvatarImage(String username) {
        ResolvedPhoto photo = findRemotePhoto(username);
        if (photo == null || photo.url() == null) {
            return null;
        }
        if (photo.url().startsWith("data:image/")) {
            return decodeDataImage(photo.url());
        }
        return fetchImage(photo.url(), photo.kycUpload());
    }

    private static AvatarImage decodeDataImage(String dataUrl) {
        int marker = dataUrl.indexOf(";base64,");
        if (marker < 0) {
            return null;
        }
        try {
            String contentType = dataUrl.substring("data:".length(), marker);
            byte[] bytes = Base64.getDecoder().decode(dataUrl.substring(marker + ";base64,".length()));
            if (bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
                return null;
            }
            return new AvatarImage(bytes, contentType);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private ResolvedPhoto findRemotePhoto(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        EmployeeIdentity identity;
        try {
            identity = jdbc.query("""
                    SELECT TOP 1 UserDP, Mobile, MailId, FirstName, LastName
                    FROM dbo.UserDetails
                    WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(LTRIM(RTRIM(?)))
                    ORDER BY CASE WHEN LOWER(LTRIM(RTRIM(IsActive))) IN ('1', 'true', 'yes') THEN 0 ELSE 1 END, _id
                    """, rs -> rs.next()
                    ? new EmployeeIdentity(
                            normalize(rs.getString("UserDP")),
                            rs.getString("Mobile"),
                            rs.getString("MailId"),
                            combineName(rs.getString("FirstName"), rs.getString("LastName")))
                    : null,
                    username.trim());
        } catch (DataAccessException ex) {
            log.warn("Employee avatar lookup unavailable: {}", ex.getClass().getSimpleName());
            return null;
        }
        if (identity == null) {
            return null;
        }
        if (identity.storedAvatarUrl() != null) {
            return new ResolvedPhoto(identity.storedAvatarUrl(), false);
        }
        Long kycEmployeeId = findKycEmployeeId(identity);
        if (kycEmployeeId == null) {
            return null;
        }
        String kycPhotoUrl = fetchKycPhotoUrl(kycEmployeeId);
        return kycPhotoUrl == null ? null : new ResolvedPhoto(kycPhotoUrl, true);
    }

    private Long findKycEmployeeId(EmployeeIdentity identity) {
        KycIndex index = kycIndex();
        if (index == null) {
            return null;
        }
        Long id = uniqueId(index.byMobile().get(normalizeMobile(identity.mobile())));
        if (id != null) {
            return id;
        }
        id = uniqueId(index.byEmail().get(normalizeEmail(identity.email())));
        if (id != null) {
            return id;
        }
        return uniqueId(index.byName().get(normalizeName(identity.fullName())));
    }

    private static Long uniqueId(List<Long> ids) {
        return ids != null && ids.size() == 1 ? ids.get(0) : null;
    }

    private KycIndex kycIndex() {
        KycIndex current = kycIndex;
        long now = System.currentTimeMillis();
        if (current != null && current.expiresAt() > now) {
            return current.success() ? current : null;
        }
        synchronized (this) {
            current = kycIndex;
            now = System.currentTimeMillis();
            if (current != null && current.expiresAt() > now) {
                return current.success() ? current : null;
            }
            KycIndex refreshed = loadKycIndex();
            kycIndex = refreshed;
            return refreshed.success() ? refreshed : null;
        }
    }

    private KycIndex loadKycIndex() {
        long now = System.currentTimeMillis();
        if (kycBaseUrl == null || kycBaseUrl.isBlank()) {
            return new KycIndex(Map.of(), Map.of(), Map.of(), false, now + INDEX_ERROR_TTL_MS);
        }
        try {
            Map<String, List<Long>> byMobile = new HashMap<>();
            Map<String, List<Long>> byEmail = new HashMap<>();
            Map<String, List<Long>> byName = new HashMap<>();
            int page = 1;
            int pagesRead = 0;
            while (page <= 10 && pagesRead < 10) {
                Map<String, Object> response = fetchJson(
                        "/api/employees/hr/employees?page=" + page + "&limit=300");
                if (response == null) {
                    break;
                }
                Object employeesValue = response.get("employees");
                if (!(employeesValue instanceof List<?> employees) || employees.isEmpty()) {
                    break;
                }
                pagesRead++;
                for (Object item : employees) {
                    if (!(item instanceof Map<?, ?> employee)) {
                        continue;
                    }
                    Long employeeId = asLong(employee.get("employeeId"));
                    if (employeeId == null) {
                        continue;
                    }
                    addKey(byMobile, normalizeMobile(asString(employee.get("mobile"))), employeeId);
                    addKey(byEmail, normalizeEmail(asString(employee.get("email"))), employeeId);
                    addKey(byName, normalizeName(asString(employee.get("fullName"))), employeeId);
                }
                Object paginationValue = response.get("pagination");
                boolean hasNext = paginationValue instanceof Map<?, ?> pagination
                        && Boolean.TRUE.equals(pagination.get("hasNextPage"));
                if (!hasNext) {
                    break;
                }
                page++;
            }
            if (pagesRead == 0) {
                return new KycIndex(Map.of(), Map.of(), Map.of(), false, now + INDEX_ERROR_TTL_MS);
            }
            return new KycIndex(byMobile, byEmail, byName, true, now + INDEX_TTL_MS);
        } catch (RuntimeException ex) {
            log.warn("KYC employee photo index unavailable: {}", ex.getClass().getSimpleName());
            return new KycIndex(Map.of(), Map.of(), Map.of(), false, now + INDEX_ERROR_TTL_MS);
        }
    }

    private String fetchKycPhotoUrl(Long employeeId) {
        long now = System.currentTimeMillis();
        PhotoUrlCache cached = photoUrlCache.get(employeeId);
        if (cached != null && cached.expiresAt() > now) {
            return cached.url();
        }
        String photoUrl = null;
        try {
            Map<String, Object> response = fetchJson("/api/employees/hr/employee/" + employeeId);
            if (response != null && response.get("kyc") instanceof Map<?, ?> kyc) {
                photoUrl = normalize(asString(kyc.get("employeePhotoUrl")));
            }
        } catch (RuntimeException ex) {
            log.warn("KYC employee photo lookup failed: {}", ex.getClass().getSimpleName());
        }
        photoUrlCache.put(employeeId, new PhotoUrlCache(
                photoUrl, now + (photoUrl == null ? INDEX_ERROR_TTL_MS : PHOTO_URL_TTL_MS)));
        return photoUrl;
    }

    private AvatarImage fetchImage(String remoteUrl, boolean kycUpload) {
        long now = System.currentTimeMillis();
        String cacheKey = (kycUpload ? "kyc:" : "raw:") + remoteUrl;
        ImageCache cached = imageCache.get(cacheKey);
        if (cached != null && cached.expiresAt() > now) {
            return new AvatarImage(cached.bytes(), cached.contentType());
        }
        try {
            ResponseEntity<byte[]> response = restClient.get()
                    .uri(URI.create(remoteUrl))
                    .accept(MediaType.ALL)
                    .retrieve()
                    .toEntity(byte[].class);
            byte[] bytes = response.getBody();
            if (!response.getStatusCode().is2xxSuccessful() || bytes == null
                    || bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
                return null;
            }
            MediaType responseType = response.getHeaders().getContentType();
            String contentType = responseType != null && "image".equalsIgnoreCase(responseType.getType())
                    ? responseType.toString()
                    : guessContentType(remoteUrl);
            if (kycUpload) {
                byte[] normalised = AvatarImageProcessor.processJpeg(bytes);
                if (normalised != null && normalised.length > 0) {
                    bytes = normalised;
                    contentType = "image/jpeg";
                }
            }
            if (imageCache.size() >= MAX_IMAGE_CACHE_ENTRIES) {
                imageCache.clear();
            }
            imageCache.put(cacheKey, new ImageCache(bytes, contentType, now + IMAGE_TTL_MS));
            return new AvatarImage(bytes, contentType);
        } catch (RuntimeException ex) {
            log.warn("Employee avatar image fetch failed: {}", ex.getClass().getSimpleName());
            return null;
        }
    }

    private Map<String, Object> fetchJson(String path) {
        return restClient.get()
                .uri(URI.create(kycBaseUrl + path))
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
    }

    /** Accepts only safe image URL/data forms so a stored value can never break the avatar renderer. */
    public static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://") || lower.startsWith("http://") || trimmed.startsWith("/")) {
            return trimmed;
        }
        if (lower.startsWith("data:image/")) {
            boolean safeImage = lower.startsWith("data:image/png;")
                    || lower.startsWith("data:image/jpeg;")
                    || lower.startsWith("data:image/jpg;")
                    || lower.startsWith("data:image/webp;")
                    || lower.startsWith("data:image/gif;");
            return safeImage && trimmed.length() <= MAX_DATA_URL_LENGTH ? trimmed : null;
        }
        return null;
    }

    private static void addKey(Map<String, List<Long>> map, String key, Long value) {
        if (key == null) {
            return;
        }
        map.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
    }

    private static String normalizeMobile(String value) {
        if (value == null) {
            return null;
        }
        String digits = value.replaceAll("\\D", "");
        if (digits.length() > 10) {
            digits = digits.substring(digits.length() - 10);
        }
        return digits.length() == 10 ? digits : null;
    }

    private static String normalizeEmail(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim().toLowerCase(Locale.ROOT);
        return trimmed.contains("@") ? trimmed : null;
    }

    private static String normalizeName(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private static String combineName(String first, String last) {
        String combined = ((first == null ? "" : first.trim()) + " "
                + (last == null ? "" : last.trim())).trim();
        return combined.isEmpty() ? null : combined;
    }

    private static String trimTrailingSlash(String value) {
        return value == null ? "" : value.replaceAll("/+$", "");
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static String guessContentType(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains(".png")) {
            return "image/png";
        }
        if (lower.contains(".webp")) {
            return "image/webp";
        }
        if (lower.contains(".gif")) {
            return "image/gif";
        }
        return "image/jpeg";
    }

    public record AvatarImage(byte[] bytes, String contentType) {
    }

    private record ResolvedPhoto(String url, boolean kycUpload) {
    }

    private record EmployeeIdentity(String storedAvatarUrl, String mobile, String email, String fullName) {
    }

    private record KycIndex(
            Map<String, List<Long>> byMobile,
            Map<String, List<Long>> byEmail,
            Map<String, List<Long>> byName,
            boolean success,
            long expiresAt) {
    }

    private record PhotoUrlCache(String url, long expiresAt) {
    }

    private record ImageCache(byte[] bytes, String contentType, long expiresAt) {
    }
}
