package com.attendance.management.service;

import com.attendance.management.dto.AdminUserDto;
import com.attendance.management.dto.BrandDto;
import com.attendance.management.dto.CatalogRowDto;
import com.attendance.management.dto.RoleDto;
import com.attendance.management.dto.UserRoleDto;
import com.attendance.management.entity.AppModule;
import com.attendance.management.entity.AppRole;
import com.attendance.management.entity.Feature;
import com.attendance.management.entity.Brand;
import com.attendance.management.entity.GeoFot;
import com.attendance.management.entity.GeoSquad;
import com.attendance.management.entity.GeoTerritory;
import com.attendance.management.entity.GeoUnit;
import com.attendance.management.entity.LookupCategory;
import com.attendance.management.entity.LookupItem;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AppModuleRepository;
import com.attendance.management.repository.AppRoleRepository;
import com.attendance.management.repository.BrandRepository;
import com.attendance.management.repository.FeatureRepository;
import com.attendance.management.repository.GeoFotRepository;
import com.attendance.management.repository.GeoSquadRepository;
import com.attendance.management.repository.GeoTerritoryRepository;
import com.attendance.management.repository.GeoUnitRepository;
import com.attendance.management.repository.LookupCategoryRepository;
import com.attendance.management.repository.LookupItemRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Read-only catalog queries for the Admin workspace (Products, Lookups and
 * Geo). The source tables are small (3 – 850 rows), so every level is loaded
 * in one query and filtered/paged in the browser. Nothing is written back.
 */
@Service
@Transactional(readOnly = true)
public class AdminCatalogService {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final BrandRepository brandRepository;
    private final LookupCategoryRepository lookupCategoryRepository;
    private final LookupItemRepository lookupItemRepository;
    private final GeoUnitRepository geoUnitRepository;
    private final GeoSquadRepository geoSquadRepository;
    private final GeoTerritoryRepository geoTerritoryRepository;
    private final GeoFotRepository geoFotRepository;
    private final UserDetailsRepository userDetailsRepository;
    private final AppRoleRepository appRoleRepository;
    private final AppModuleRepository appModuleRepository;
    private final FeatureRepository featureRepository;

    public AdminCatalogService(
            BrandRepository brandRepository,
            LookupCategoryRepository lookupCategoryRepository,
            LookupItemRepository lookupItemRepository,
            GeoUnitRepository geoUnitRepository,
            GeoSquadRepository geoSquadRepository,
            GeoTerritoryRepository geoTerritoryRepository,
            GeoFotRepository geoFotRepository,
            UserDetailsRepository userDetailsRepository,
            AppRoleRepository appRoleRepository,
            AppModuleRepository appModuleRepository,
            FeatureRepository featureRepository) {
        this.brandRepository = brandRepository;
        this.lookupCategoryRepository = lookupCategoryRepository;
        this.lookupItemRepository = lookupItemRepository;
        this.geoUnitRepository = geoUnitRepository;
        this.geoSquadRepository = geoSquadRepository;
        this.geoTerritoryRepository = geoTerritoryRepository;
        this.geoFotRepository = geoFotRepository;
        this.userDetailsRepository = userDetailsRepository;
        this.appRoleRepository = appRoleRepository;
        this.appModuleRepository = appModuleRepository;
        this.featureRepository = featureRepository;
    }

    /** User management rows straight from dbo.UserDetails. */
    public List<AdminUserDto> adminUsers() {
        List<AdminUserDto> rows = userDetailsRepository.findAll().stream()
                .map(row -> new AdminUserDto(
                        row.getId(),
                        textOrNull(row.getUserName()),
                        textOrNull(row.getFirstName()),
                        textOrNull(row.getLastName()),
                        textOrNull(row.getMobile()),
                        textOrNull(row.getRoleName()),
                        textOrNull(row.getVersionNo()),
                        formatIstDate(row.getDateOfJoining()),
                        formatIstDate(row.getDateOfResignOrBreak()),
                        textOrNull(row.getGreytHR()),
                        parseActive(row.getActive()),
                        textOrNull(row.getUnitName()),
                        textOrNull(row.getSquadName()),
                        textOrNull(row.getTerritoryName()),
                        textOrNull(row.getFotName()),
                        textOrNull(row.getPassword())))
                .toList();
        return sortedByName(rows, AdminUserDto::userName);
    }

    /** Minimal role lookup for attendance screens; does not return passwords. */
    public List<UserRoleDto> userRoles() {
        return userDetailsRepository.findAll().stream()
                .filter(row -> textOrNull(row.getUserName()) != null)
                .map(row -> new UserRoleDto(
                        textOrNull(row.getUserName()),
                        textOrNull(row.getRoleName())))
                .toList();
    }

    public List<BrandDto> brands() {
        List<BrandDto> rows = brandRepository.findAll().stream()
                .map(row -> new BrandDto(
                        row.getId(),
                        parseMultilingual(row.getBrandName()),
                        parseMultilingual(row.getCategoryName()),
                        parseMultilingual(row.getSegmentName()),
                        parseActive(row.getActive())))
                .toList();
        return sortedByName(rows, BrandDto::name);
    }

    /** Active product-category names from dbo.ProductCategory. */
    public List<String> productCategories() {
        return brandRepository.findActiveProductCategoryNames().stream()
                .map(AdminCatalogService::parseMultilingual)
                .filter(name -> name != null && !name.isBlank())
                .map(String::trim)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    /** Roles from dbo.Role with the number of users currently assigned. */
    public List<RoleDto> roles() {
        return roles(null);
    }

    /** Roles filtered by the native active flag when requested. */
    public List<RoleDto> roles(Boolean activeOnly) {
        Map<String, Long> counts = userDetailsRepository.findAll().stream()
                .map(UserDetails::getRoleName)
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.groupingBy(
                        value -> value.trim().toLowerCase(Locale.ROOT),
                        Collectors.counting()));

        // dbo.Role contains legacy names with trailing spaces (for example
        // "Finance "), so collapse rows whose trimmed, case-insensitive names
        // match. Prefer the clean row (no surrounding whitespace) as the
        // canonical record while keeping the combined employee count.
        Map<String, RoleDto> merged = new java.util.LinkedHashMap<>();
        for (AppRole row : appRoleRepository.findAll()) {
            String name = textOrNull(row.getRoleName());
            if (name == null) {
                continue;
            }
            String key = name.trim().toLowerCase(Locale.ROOT);
            RoleDto candidate = new RoleDto(
                    row.getId(),
                    textOrNull(row.getRoleId()),
                    name,
                    textOrNull(row.getGeoLevel()),
                    parseActive(row.getActive()),
                    counts.getOrDefault(key, 0L),
                    textOrNull(row.getTenantId()),
                    textOrNull(row.getTenantName()));
            RoleDto existing = merged.get(key);
            if (existing == null) {
                merged.put(key, candidate);
            } else {
                boolean preferCandidate = row.getRoleName().equals(name);
                RoleDto base = preferCandidate ? candidate : existing;
                RoleDto other = preferCandidate ? existing : candidate;
                merged.put(key, new RoleDto(
                        base.id(),
                        base.roleId(),
                        base.name(),
                        base.geoLevel(),
                        base.active() || other.active(),
                        base.employeeCount(),
                        base.tenantId(),
                        base.tenantName()));
            }
        }
        return sortedByName(new java.util.ArrayList<>(merged.values()), RoleDto::name).stream()
                .filter(row -> activeOnly == null || row.active() == activeOnly)
                .toList();
    }

    /** One role by its business RoleId. */
    public RoleDto role(String roleId) {
        String id = textOrNull(roleId);
        if (id == null) {
            throw new com.attendance.management.exception.ResourceNotFoundException(
                    "Role not found.");
        }
        return roles().stream()
                .filter(row -> id.equalsIgnoreCase(textOrNull(row.roleId())))
                .findFirst()
                .orElseThrow(() -> new com.attendance.management.exception.ResourceNotFoundException(
                        "Role not found."));
    }

    /** Module registry, ordered by ModuleId like the source admin screen. */
    public List<CatalogRowDto> modules() {
        return modules(null, null);
    }

    /** Module registry, optionally filtered to one tenant. */
    public List<CatalogRowDto> modules(String tenantId) {
        return modules(null, tenantId);
    }

    /** Module registry, filtered by a free-text search and/or tenant. */
    public List<CatalogRowDto> modules(String search, String tenantId) {
        String needle = textOrNull(search);
        String tenant = textOrNull(tenantId);
        String lowerNeedle = needle == null ? null : needle.toLowerCase(Locale.ROOT);
        return appModuleRepository.findAll().stream()
                .filter(row -> tenant == null
                        || tenant.equalsIgnoreCase(textOrNull(row.getTenantId())))
                .filter(row -> lowerNeedle == null
                        || containsIgnoreCase(row.getModuleName(), lowerNeedle)
                        || containsIgnoreCase(row.getModuleId(), lowerNeedle))
                .sorted(Comparator.comparing(
                        row -> row.getModuleId() == null ? "" : row.getModuleId()))
                .map(row -> new CatalogRowDto(
                        row.getId(),
                        null,
                        textOrNull(row.getModuleName()),
                        textOrNull(row.getModuleId()),
                        parseActive(row.getActive()),
                        null,
                        null,
                        null,
                        textOrNull(row.getTenantId()),
                        textOrNull(row.getTenantName()),
                        null,
                        null))
                .toList();
    }

    /** Features per module, ordered by ModuleId then FeatureId. */
    public List<CatalogRowDto> features() {
        return features(null, null, null);
    }

    /** Features filtered by tenant and feature/module/alias text. */
    public List<CatalogRowDto> features(String search, String tenantId) {
        return features(search, tenantId, null);
    }

    /** Features filtered by tenant, module and feature/module/alias text. */
    public List<CatalogRowDto> features(String search, String tenantId, String moduleId) {
        String needle = textOrNull(search);
        String tenant = textOrNull(tenantId);
        String module = textOrNull(moduleId);
        String lowerNeedle = needle == null ? null : needle.toLowerCase(Locale.ROOT);
        return featureRepository.findAll().stream()
                .filter(row -> tenant == null
                        || tenant.equalsIgnoreCase(textOrNull(row.getTenantId())))
                .filter(row -> module == null
                        || module.equalsIgnoreCase(textOrNull(row.getModuleId())))
                .filter(row -> lowerNeedle == null
                        || containsIgnoreCase(row.getFeatureName(), lowerNeedle)
                        || containsIgnoreCase(row.getAliasFeatureId(), lowerNeedle)
                        || containsIgnoreCase(row.getModuleName(), lowerNeedle))
                .sorted(Comparator
                        .comparing((Feature row) -> row.getModuleId() == null ? "" : row.getModuleId())
                        .thenComparing(row -> row.getFeatureId() == null ? "" : row.getFeatureId()))
                .map(row -> new CatalogRowDto(
                        row.getId(),
                        textOrNull(row.getModuleName()),
                        textOrNull(row.getFeatureName()),
                        textOrNull(row.getAliasFeatureId()),
                        parseActive(row.getActive()),
                        null,
                        null,
                        null,
                        textOrNull(row.getTenantId()),
                        textOrNull(row.getTenantName()),
                        null,
                        null))
                .toList();
    }

    private static boolean containsIgnoreCase(String value, String lowerNeedle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerNeedle);
    }

    public List<CatalogRowDto> lookupCategories() {
        List<CatalogRowDto> rows = lookupCategoryRepository.findAll().stream()
                .map(row -> new CatalogRowDto(
                        row.getId(), null, row.getName(), row.getCode(), parseActive(row.getActive())))
                .toList();
        return sortedByName(rows, CatalogRowDto::name);
    }

    public List<CatalogRowDto> lookupItems() {
        return lookupItemRepository.findAll().stream()
                .sorted(Comparator
                        .comparing((LookupItem row) -> row.getCategoryId() == null ? "" : row.getCategoryId())
                        .thenComparing(row -> row.getItemId() == null ? "" : row.getItemId()))
                .map(row -> {
                    LookupLang lang = parseLookupLang(row.getLangData());
                    String lookupName = textOrDefault(
                            lang.english(),
                            textOrDefault(row.getValue(), row.getItemId()));
                    String config = row.getPrefix() == null ? "" : row.getPrefix().trim();
                    String threshold = textOrDefault(
                            lang.threshold(),
                            textOrDefault(row.getHebrewValue(), ""));
                    return new CatalogRowDto(
                            row.getId(),
                            textOrNull(row.getCategoryName()),
                            lookupName,
                            textOrNull(row.getItemId()),
                            parseActive(row.getActive()),
                            null,
                            null,
                            null,
                            null,
                            null,
                            config,
                            threshold);
                })
                .toList();
    }

    private record LookupLang(String english, String threshold) {
    }

    private static LookupLang parseLookupLang(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.startsWith("{")) {
            try {
                JsonNode node = JSON.readTree(trimmed);
                String english = node.hasNonNull("en") ? textOrNull(node.get("en").asText()) : null;
                String threshold = node.hasNonNull("he") ? textOrNull(node.get("he").asText()) : null;
                return new LookupLang(english, threshold);
            } catch (Exception ex) {
                return new LookupLang(null, null);
            }
        }
        return new LookupLang(null, null);
    }

    public List<CatalogRowDto> geo(String level) {
        if (level == null || level.isBlank()) {
            throw new InvalidFilterException(
                    "A geo level is required: units, squads, territories or fots.");
        }
        return switch (level.trim().toLowerCase(Locale.ROOT)) {
            case "units" -> sortedByName(geoUnitRepository.findAll().stream()
                    .map(row -> new CatalogRowDto(
                            row.getId(), row.getCountry(), row.getName(), row.getCode(),
                            parseActive(row.getActive())))
                    .toList(), CatalogRowDto::name);
            case "squads" -> sortedByName(geoSquadRepository.findAll().stream()
                    .map(row -> new CatalogRowDto(
                            row.getId(), row.getParentName(), row.getName(), row.getCode(),
                            parseActive(row.getActive())))
                    .toList(), CatalogRowDto::name);
            case "territories" -> sortedByName(geoTerritoryRepository.findAll().stream()
                    .map(row -> new CatalogRowDto(
                            row.getId(), row.getParentName(), row.getName(), row.getCode(),
                            parseActive(row.getActive())))
                    .toList(), CatalogRowDto::name);
            case "fots" -> sortedByName(geoFotRepository.findAll().stream()
                    .map(row -> new CatalogRowDto(
                            row.getId(), row.getParentName(), row.getName(), row.getCode(),
                            parseActive(row.getActive()),
                            row.getCountry(), row.getUnit(), row.getSquad()))
                    .toList(), CatalogRowDto::name);
            default -> throw new InvalidFilterException(
                    "Unknown geo level '" + level + "'. Use units, squads, territories or fots.");
        };
    }

    /* ---------------- helpers (package-private for tests) ---------------- */

    /**
     * Brand columns are stored either as multilingual JSON
     * ({@code {"en":"Acerbo"}}) or as plain text. Returns the English text,
     * the plain text, or null when nothing usable is stored.
     */
    static String parseMultilingual(String raw) {
        String trimmed = raw == null ? null : raw.trim();
        if (trimmed == null || trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("{")) {
            try {
                JsonNode node = JSON.readTree(trimmed);
                JsonNode english = node.get("en");
                if (english != null && !english.isNull()) {
                    String value = english.asText("").trim();
                    return value.isEmpty() ? null : value;
                }
            } catch (Exception ex) {
                // Malformed payload: never show raw JSON to the user.
            }
            return null;
        }
        return trimmed;
    }

    /** IsActive is stored as text: "1"/"true" means active. */
    static boolean parseActive(String raw) {
        if (raw == null) {
            return false;
        }
        String value = raw.trim();
        return "1".equals(value) || "true".equalsIgnoreCase(value);
    }

    private static String textOrDefault(String value, String fallback) {
        String trimmed = value == null ? null : value.trim();
        return trimmed == null || trimmed.isEmpty() ? fallback : trimmed;
    }

    private static String textOrNull(String value) {
        String trimmed = value == null ? null : value.trim();
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * Joining/resign columns are stored as ISO text with a numeric offset
     * ({@code 2025-07-31T18:30:00.000+0000}) and use {@code 0001-01-01} for
     * "no date". The UI shows the IST calendar date (dd-MM-yyyy), matching the
     * source system's display.
     */
    static String formatIstDate(String raw) {
        String trimmed = raw == null ? null : raw.trim();
        if (trimmed == null || trimmed.length() < 10 || trimmed.startsWith("0001-01-01")) {
            return null;
        }
        try {
            String normalised = trimmed.replaceFirst("([+-]\\d{2})(\\d{2})$", "$1:$2");
            OffsetDateTime parsed = OffsetDateTime.parse(normalised);
            return parsed.atZoneSameInstant(IST).toLocalDate().format(DISPLAY_DATE);
        } catch (RuntimeException ex) {
            try {
                return LocalDate.parse(trimmed.substring(0, 10)).format(DISPLAY_DATE);
            } catch (RuntimeException ignored) {
                return null;
            }
        }
    }

    private static <T> List<T> sortedByName(List<T> rows, Function<T, String> name) {
        return rows.stream()
                .sorted(Comparator.comparing(name,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }
}
