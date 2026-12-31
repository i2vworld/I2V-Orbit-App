package com.attendance.management.service;

import com.attendance.management.dto.AdminVendorDto;
import com.attendance.management.dto.AdminVendorInput;
import com.attendance.management.dto.VendorBillDto;
import com.attendance.management.dto.VendorBillInput;
import com.attendance.management.dto.VendorContextDto;
import com.attendance.management.exception.DuplicateVendorBankAccountException;
import com.attendance.management.exception.InvalidFilterException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * Read and write operations for Admin -> Vendors backed by dbo.Vendors.
 *
 * <p>Legacy columns hold name, supplies, hierarchy and status. The extended
 * profile fields requested by the vendor dialog (service, contact, bank and
 * tax details) are stored as versioned JSON in the existing __mongo_raw
 * column so no database schema change is required and legacy raw payloads
 * are preserved.</p>
 */
@Service
public class AdminVendorService {

    private static final DateTimeFormatter NOW_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PROFILE_VERSION_KEY = "__vendorProfileVersion";
    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_SUPPLIES_LENGTH = 500;
    private static final int MAX_BILL_FILE_BYTES = 10 * 1024 * 1024;
    private static final int MAX_BILLS_PER_VENDOR = 200;
    private static final double MAX_BILL_AMOUNT = 1_000_000_000_000d;

    private static final Pattern MOBILE_PATTERN = Pattern.compile("^[6-9][0-9]{9}$");
    private static final Pattern BANK_ACCOUNT_PATTERN = Pattern.compile("^[0-9]{9,18}$");
    private static final Pattern IFSC_PATTERN = Pattern.compile("^[A-Z]{4}0[A-Z0-9]{6}$");
    private static final Pattern PAN_PATTERN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]$");
    private static final Pattern GST_PATTERN =
            Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$");

    private final JdbcTemplate jdbc;

    public AdminVendorService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Resolve the Operations Manager's Unit / Squad / Territory scope.
     *
     * <p>The legacy UserDetails geo columns are checked first. When they are
     * empty, the active SalesArea entries in UserAccessControlMapping are used
     * to resolve the assigned L2/L3/L4 IDs into their display names.</p>
     */
    @Transactional(readOnly = true)
    public VendorContextDto vendorContext(String username, boolean operationsManager) {
        if (!operationsManager) {
            return new VendorContextDto(false, null, null, null,
                    List.of(), List.of(), List.of());
        }
        String user = clean(username);
        if (user.isEmpty()) {
            return new VendorContextDto(true, null, null, null,
                    List.of(), List.of(), List.of());
        }

        Map<String, GeoRow> unitsById = new HashMap<>();
        Map<String, GeoRow> unitsByName = new HashMap<>();
        Map<String, GeoRow> squadsById = new HashMap<>();
        Map<String, GeoRow> squadsByName = new HashMap<>();
        Map<String, GeoRow> territoriesById = new HashMap<>();
        Map<String, GeoRow> territoriesByName = new HashMap<>();

        jdbc.queryForList("SELECT L2Id, L2Name, L1Id, L1Name FROM dbo.L2").forEach(row -> {
            String id = value(row, "L2Id");
            String name = value(row, "L2Name");
            if (name.isEmpty()) return;
            GeoRow unit = new GeoRow(id, name, value(row, "L1Id"), value(row, "L1Name"));
            if (!id.isEmpty()) unitsById.put(keyOf(id), unit);
            unitsByName.put(keyOf(name), unit);
        });
        jdbc.queryForList("SELECT L3Id, L3Name, L2Id, L2Name FROM dbo.L3").forEach(row -> {
            String id = value(row, "L3Id");
            String name = value(row, "L3Name");
            if (name.isEmpty()) return;
            GeoRow squad = new GeoRow(id, name, value(row, "L2Id"), value(row, "L2Name"));
            if (!id.isEmpty()) squadsById.put(keyOf(id), squad);
            squadsByName.put(keyOf(name), squad);
        });
        jdbc.queryForList("SELECT L4Id, L4Name, L3Id, L3Name FROM dbo.L4").forEach(row -> {
            String id = value(row, "L4Id");
            String name = value(row, "L4Name");
            if (name.isEmpty()) return;
            GeoRow territory = new GeoRow(id, name, value(row, "L3Id"), value(row, "L3Name"));
            if (!id.isEmpty()) territoriesById.put(keyOf(id), territory);
            territoriesByName.put(keyOf(name), territory);
        });

        Map<String, String> unitNames = new LinkedHashMap<>();
        Map<String, String> squadNames = new LinkedHashMap<>();
        Map<String, String> territoryNames = new LinkedHashMap<>();

        // Active SalesArea mapping, e.g. [{"L2":"L2002","L3":"L30014","L4":""}].
        List<Map<String, Object>> mappings = jdbc.queryForList("""
                SELECT SalesArea
                FROM dbo.UserAccessControlMapping
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                  AND LTRIM(RTRIM(ISNULL(IsActive, ''))) IN ('1', 'true', 'yes')
                """, user);
        for (Map<String, Object> mapping : mappings) {
            String salesArea = value(mapping, "SalesArea");
            if (salesArea.isEmpty()) continue;
            try {
                JsonNode root = JSON.readTree(salesArea);
                if (root == null || !root.isArray()) continue;
                for (JsonNode entry : root) {
                    GeoRow unit = lookupByMap(unitsById, jsonText(entry, "L2"));
                    GeoRow squad = lookupByMap(squadsById, jsonText(entry, "L3"));
                    GeoRow territory = lookupByMap(territoriesById, jsonText(entry, "L4"));
                    if (squad == null && territory != null) {
                        squad = lookupByMap(squadsById, territory.parentId());
                        if (squad == null) squad = lookupByMap(squadsByName, territory.parentName());
                    }
                    if (unit == null && squad != null) {
                        unit = lookupByMap(unitsById, squad.parentId());
                        if (unit == null) unit = lookupByMap(unitsByName, squad.parentName());
                    }
                    if (territory != null) addUniqueName(territoryNames, territory.name());
                    if (squad != null) addUniqueName(squadNames, squad.name());
                    if (unit != null) addUniqueName(unitNames, unit.name());
                }
            } catch (Exception ignored) {
                // Ignore malformed legacy mapping rows; fall back to UserDetails.
            }
        }

        // UserDetails geo values act as explicit primary assignments.
        List<Map<String, Object>> userRows = jdbc.queryForList("""
                SELECT TOP 1 L1Name, L2Name, L3Name, L4Name, L5Name
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                ORDER BY CASE WHEN LTRIM(RTRIM(ISNULL(IsActive, ''))) IN ('1', 'true', 'yes') THEN 0 ELSE 1 END, _id
                """, user);
        String detailUnit = "";
        String detailSquad = "";
        String detailTerritory = "";
        if (!userRows.isEmpty()) {
            Map<String, Object> row = userRows.get(0);
            detailUnit = value(row, "L2Name");
            detailSquad = value(row, "L3Name");
            detailTerritory = value(row, "L4Name");
        }

        GeoRow detailSquadRow = lookupByMap(squadsByName, detailSquad);
        GeoRow detailTerritoryRow = lookupByMap(territoriesByName, detailTerritory);
        GeoRow detailUnitRow = lookupByMap(unitsByName, detailUnit);
        if (detailUnitRow == null && detailSquadRow != null) {
            detailUnitRow = lookupByMap(unitsById, detailSquadRow.parentId());
            if (detailUnitRow == null) detailUnitRow = lookupByMap(unitsByName, detailSquadRow.parentName());
        }
        if (detailSquadRow == null && detailTerritoryRow != null) {
            detailSquadRow = lookupByMap(squadsById, detailTerritoryRow.parentId());
            if (detailSquadRow == null) detailSquadRow = lookupByMap(squadsByName, detailTerritoryRow.parentName());
        }
        if (detailUnitRow == null && detailSquadRow != null) {
            detailUnitRow = lookupByMap(unitsById, detailSquadRow.parentId());
            if (detailUnitRow == null) detailUnitRow = lookupByMap(unitsByName, detailSquadRow.parentName());
        }

        if (detailUnitRow != null) {
            addUniqueName(unitNames, detailUnitRow.name());
        } else if (!detailUnit.isEmpty()) {
            addUniqueName(unitNames, detailUnit);
        }
        if (detailSquadRow != null) {
            addUniqueName(squadNames, detailSquadRow.name());
        } else if (!detailSquad.isEmpty()) {
            addUniqueName(squadNames, detailSquad);
        }
        if (detailTerritoryRow != null) {
            addUniqueName(territoryNames, detailTerritoryRow.name());
        } else if (!detailTerritory.isEmpty()) {
            addUniqueName(territoryNames, detailTerritory);
        }

        List<String> units = sortedNames(unitNames);
        List<String> squads = sortedNames(squadNames);
        List<String> territories = sortedNames(territoryNames);
        String primaryUnit = firstPrimary(
                detailUnitRow != null ? detailUnitRow.name() : detailUnit, units);
        String primarySquad = firstPrimary(
                detailSquadRow != null ? detailSquadRow.name() : detailSquad, squads);
        String primaryTerritory = firstPrimary(
                detailTerritoryRow != null ? detailTerritoryRow.name() : detailTerritory,
                territories);

        return new VendorContextDto(
                true, primaryUnit, primarySquad, primaryTerritory,
                units, squads, territories);
    }

    @Transactional(readOnly = true)
    public List<AdminVendorDto> vendors() {
        return jdbc.query("""
                SELECT _id, VendorId, VendorName, Description,
                       L1Name, L2Name, L3Name, L4Name, IsActive, __mongo_raw
                FROM dbo.Vendors
                ORDER BY LOWER(LTRIM(RTRIM(COALESCE(VendorName, '')))), VendorId
                """, (rs, rowNum) -> {
            VendorProfile profile = parseProfile(rs.getString("__mongo_raw"));
            List<VendorBillDto> bills = profile.bills().stream()
                    .map(VendorBill::toDto)
                    .toList();
            double totalBillAmount = profile.bills().stream()
                    .mapToDouble(VendorBill::amount)
                    .sum();
            return new AdminVendorDto(
                    trimToNull(rs.getString("_id")),
                    trimToNull(rs.getString("VendorId")),
                    trimToNull(rs.getString("VendorName")),
                    profile.serviceTypeName(),
                    profile.mobile(),
                    profile.address(),
                    trimToNull(rs.getString("L1Name")),
                    trimToNull(rs.getString("L2Name")),
                    trimToNull(rs.getString("L3Name")),
                    trimToNull(rs.getString("L4Name")),
                    splitSupplies(rs.getString("Description")),
                    profile.bankAccountNumber(),
                    profile.ifscCode(),
                    profile.bankName(),
                    profile.panNumber(),
                    profile.gstNumber(),
                    parseActive(rs.getString("IsActive")),
                    bills,
                    roundMoney(totalBillAmount));
        });
    }

    @Transactional
    public synchronized void saveVendor(String id, AdminVendorInput input) {
        if (input == null) {
            throw new InvalidFilterException("Vendor details are required.");
        }

        boolean create = isBlank(id);
        ExistingVendor existing = create ? null : loadExisting(id);
        if (!create && existing == null) {
            throw new InvalidFilterException("Vendor not found.");
        }

        String name = require(input.vendorName(), "Please enter Vendor Name");
        if (name.length() > MAX_NAME_LENGTH) {
            throw new InvalidFilterException(
                    "Vendor Name must be " + MAX_NAME_LENGTH + " characters or fewer.");
        }

        String serviceType = require(input.serviceTypeName(), "Please select Type of service");
        if (serviceType.length() > 100) {
            throw new InvalidFilterException("Type of service must be 100 characters or fewer.");
        }

        String mobile = clean(input.mobile());
        if (!mobile.isEmpty()) {
            if (!MOBILE_PATTERN.matcher(mobile).matches()) {
                throw new InvalidFilterException(
                        "Mobile must be a 10-digit number starting with 6-9.");
            }
        }

        String address = clean(input.address());
        if (address.length() > 500) {
            throw new InvalidFilterException("Address must be 500 characters or fewer.");
        }

        String supplies = String.join(", ", normaliseSupplies(input.supplies()));
        if (supplies.length() > MAX_SUPPLIES_LENGTH) {
            throw new InvalidFilterException(
                    "Supplies must be " + MAX_SUPPLIES_LENGTH + " characters or fewer.");
        }

        String bankAccount = require(input.bankAccountNumber(), "Please enter Bank account number");
        if (!BANK_ACCOUNT_PATTERN.matcher(bankAccount).matches()) {
            throw new InvalidFilterException("Bank account number must contain 9 to 18 digits.");
        }

        String ifsc = require(input.ifscCode(), "Please enter IFSC code").toUpperCase(Locale.ROOT);
        if (!IFSC_PATTERN.matcher(ifsc).matches()) {
            throw new InvalidFilterException("IFSC code must look like SBIN0001234.");
        }

        String bankName = require(input.bankName(), "Please enter Bank name")
                .replaceAll("\\s+", " ");
        if (bankName.length() > 100) {
            throw new InvalidFilterException("Bank name must be 100 characters or fewer.");
        }

        String pan = clean(input.panNumber()).toUpperCase(Locale.ROOT);
        if (!pan.isEmpty() && !PAN_PATTERN.matcher(pan).matches()) {
            throw new InvalidFilterException("PAN number must look like ABCDE1234F.");
        }

        String gst = clean(input.gstNumber()).toUpperCase(Locale.ROOT);
        if (!gst.isEmpty() && !GST_PATTERN.matcher(gst).matches()) {
            throw new InvalidFilterException(
                    "GST number must be a valid 15-character GSTIN.");
        }
        if (existing != null && existing.profile() != null) {
            if (pan.isEmpty()) {
                String existingPan = clean(existing.profile().panNumber()).toUpperCase(Locale.ROOT);
                if (!existingPan.isEmpty()) pan = existingPan;
            }
            if (gst.isEmpty()) {
                String existingGst = clean(existing.profile().gstNumber()).toUpperCase(Locale.ROOT);
                if (!existingGst.isEmpty()) gst = existingGst;
            }
        }

        List<VendorBill> bills = mergeBills(existing, input);

        BankAccountOwner bankOwner = findBankAccountOwner(bankAccount, ifsc, id);
        if (bankOwner != null) {
            throw new DuplicateVendorBankAccountException(
                    bankAccountDuplicateMessage(bankAccount, ifsc, bankOwner),
                    bankOwner.id(),
                    bankOwner.vendorId(),
                    bankOwner.vendorName());
        }

        if (create || !equalsIgnoreCase(existing.vendorName(), name)) {
            Integer duplicates = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM dbo.Vendors
                    WHERE LOWER(LTRIM(RTRIM(COALESCE(VendorName, '')))) = LOWER(?)
                    """, Integer.class, name);
            if (duplicates != null && duplicates > 0) {
                throw new InvalidFilterException("A vendor with this name already exists.");
            }
        }

        if (!pan.isEmpty() && profileValueExists("$.panNumber", pan, id)) {
            throw new InvalidFilterException("This PAN number is already used by another vendor.");
        }
        if (!gst.isEmpty() && profileValueExists("$.gstNumber", gst, id)) {
            throw new InvalidFilterException("This GST number is already used by another vendor.");
        }

        LocationValues location = resolveLocation(input, existing);
        String active = input.active() ? "1" : "0";
        String now = nowIso();

        String legacyRaw = "";
        if (existing != null) {
            if (existing.profile().extended()) {
                legacyRaw = nullToEmpty(existing.profile().legacyRaw());
            } else {
                legacyRaw = nullToEmpty(existing.raw());
            }
        }
        String profileJson = buildProfileJson(
                serviceType, mobile, address, bankAccount, ifsc, bankName, pan, gst, legacyRaw, bills);

        if (create) {
            String key = nextRowKey();
            String vendorId = nextVendorId();
            jdbc.update("""
                    INSERT INTO dbo.Vendors
                    (_id, VendorId, VendorName, Description, IsActive,
                     L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name,
                     L5Id, L5Name, CreatedBy, CreatedDate, UpdatedBy, UpdatedDate, __mongo_raw)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, NULL, 'Admin', ?, NULL, NULL, ?)
                    """,
                    key, vendorId, name, supplies, active,
                    location.l1Id(), location.l1Name(),
                    location.l2Id(), location.l2Name(),
                    location.l3Id(), location.l3Name(),
                    location.l4Id(), location.l4Name(),
                    now, profileJson);
            return;
        }

        int updated = jdbc.update("""
                UPDATE dbo.Vendors
                SET VendorName = ?, Description = ?, IsActive = ?,
                    L1Id = ?, L1Name = ?, L2Id = ?, L2Name = ?,
                    L3Id = ?, L3Name = ?, L4Id = ?, L4Name = ?,
                    UpdatedBy = 'Admin', UpdatedDate = ?, __mongo_raw = ?
                WHERE _id = ?
                """,
                name, supplies, active,
                location.l1Id(), location.l1Name(),
                location.l2Id(), location.l2Name(),
                location.l3Id(), location.l3Name(),
                location.l4Id(), location.l4Name(),
                now, profileJson, id);
        if (updated == 0) {
            throw new InvalidFilterException("Vendor not found.");
        }
    }

    /* ---------------- package-private helpers (tested directly) ---------------- */

    static List<String> splitSupplies(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return normaliseSupplies(List.of(raw));
    }

    static List<String> normaliseSupplies(List<String> raw) {
        Map<String, String> unique = new LinkedHashMap<>();
        if (raw == null) {
            return List.of();
        }
        for (String entry : raw) {
            if (entry == null) {
                continue;
            }
            for (String part : entry.split(",")) {
                String item = part.trim();
                if (!item.isEmpty()) {
                    unique.putIfAbsent(item.toLowerCase(Locale.ROOT), item);
                }
            }
        }
        return List.copyOf(unique.values());
    }

    static boolean parseActive(String raw) {
        if (raw == null) {
            return false;
        }
        String value = raw.trim();
        return "1".equals(value) || "true".equalsIgnoreCase(value) || "yes".equalsIgnoreCase(value);
    }

    static VendorProfile parseProfile(String raw) {
        if (raw == null || !raw.contains(PROFILE_VERSION_KEY)) {
            return VendorProfile.EMPTY;
        }
        try {
            JsonNode node = JSON.readTree(raw);
            if (node == null || !node.has(PROFILE_VERSION_KEY)) {
                return VendorProfile.EMPTY;
            }
            return new VendorProfile(
                    true,
                    jsonText(node, "serviceTypeName"),
                    jsonText(node, "mobile"),
                    jsonText(node, "address"),
                    jsonText(node, "bankAccountNumber"),
                    jsonText(node, "ifscCode"),
                    jsonText(node, "bankName"),
                    jsonText(node, "panNumber"),
                    jsonText(node, "gstNumber"),
                    jsonText(node, "legacyRaw"),
                    parseBills(node.get("bills")));
        } catch (Exception ex) {
            // Legacy dbo.Vendors rows hold Mongo shell export text, not JSON.
            return VendorProfile.EMPTY;
        }
    }

    private static List<VendorBill> parseBills(JsonNode billsNode) {
        if (billsNode == null || !billsNode.isArray()) {
            return List.of();
        }
        List<VendorBill> bills = new ArrayList<>();
        for (JsonNode node : billsNode) {
            if (node == null || !node.isObject()) {
                continue;
            }
            String id = jsonText(node, "id");
            if (id == null) {
                continue;
            }
            String fileName = jsonText(node, "fileName");
            String mimeType = jsonText(node, "mimeType");
            String uploadedAt = jsonText(node, "uploadedAt");
            String contentBase64 = jsonText(node, "contentBase64");
            JsonNode sizeNode = node.get("sizeBytes");
            JsonNode amountNode = node.get("amount");
            long sizeBytes = sizeNode != null && sizeNode.isNumber()
                    ? sizeNode.asLong()
                    : 0L;
            double amount = amountNode != null && amountNode.isNumber()
                    ? amountNode.asDouble()
                    : 0.0;
            bills.add(new VendorBill(
                    id,
                    fileName == null ? "Bill" : fileName,
                    mimeType == null ? "application/octet-stream" : mimeType,
                    sizeBytes,
                    roundMoney(amount),
                    uploadedAt == null ? "" : uploadedAt,
                    contentBase64 == null ? "" : contentBase64));
        }
        return List.copyOf(bills);
    }

    /* ---------------- internal helpers ---------------- */

    private String buildProfileJson(
            String serviceType,
            String mobile,
            String address,
            String bankAccount,
            String ifsc,
            String bankName,
            String pan,
            String gst,
            String legacyRaw,
            List<VendorBill> bills) {
        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put(PROFILE_VERSION_KEY, 1);
        profile.put("serviceTypeName", serviceType);
        profile.put("mobile", mobile);
        profile.put("address", address);
        profile.put("bankAccountNumber", bankAccount);
        profile.put("ifscCode", ifsc);
        profile.put("bankName", bankName);
        profile.put("panNumber", pan);
        profile.put("gstNumber", gst);
        if (!isBlank(legacyRaw)) {
            profile.put("legacyRaw", legacyRaw);
        }
        List<Map<String, Object>> storedBills = new ArrayList<>();
        for (VendorBill bill : bills) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", bill.id());
            entry.put("fileName", bill.fileName());
            entry.put("mimeType", bill.mimeType());
            entry.put("sizeBytes", bill.sizeBytes());
            entry.put("amount", bill.amount());
            entry.put("uploadedAt", bill.uploadedAt());
            if (!isBlank(bill.contentBase64())) {
                entry.put("contentBase64", bill.contentBase64());
            }
            storedBills.add(entry);
        }
        profile.put("bills", storedBills);
        try {
            return JSON.writeValueAsString(profile);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not store vendor profile details.", ex);
        }
    }

    private List<VendorBill> mergeBills(ExistingVendor existing, AdminVendorInput input) {
        List<VendorBill> bills = new ArrayList<>();
        if (existing != null) {
            bills.addAll(existing.profile().bills());
        }
        List<VendorBillInput> incoming = input.newBills() == null
                ? List.of()
                : input.newBills();
        if (!incoming.isEmpty()) {
            for (VendorBillInput rawBill : incoming) {
                if (rawBill == null) {
                    continue;
                }
                String fileName = clean(rawBill.fileName());
                if (fileName.isEmpty()) {
                    fileName = "Bill";
                }
                if (fileName.length() > 220) {
                    throw new InvalidFilterException(
                            "Bill file name must be 220 characters or fewer.");
                }
                String mimeType = clean(rawBill.mimeType());
                if (mimeType.isEmpty() || mimeType.length() > 120) {
                    mimeType = "application/octet-stream";
                }
                String content = clean(rawBill.contentBase64());
                byte[] bytes = decodeBillContent(content);
                if (bytes.length == 0) {
                    throw new InvalidFilterException("Bill file is empty.");
                }
                if (bytes.length > MAX_BILL_FILE_BYTES) {
                    throw new InvalidFilterException(
                            "Bill file must be 10 MB or smaller.");
                }
                Double rawAmount = rawBill.amount() != null
                        ? rawBill.amount()
                        : input.billAmount();
                double amount = requireBillAmount(rawAmount, true);
                String uploadedAt = clean(rawBill.uploadedAt());
                if (uploadedAt.isEmpty()) {
                    uploadedAt = nowIso();
                }
                bills.add(new VendorBill(
                        nextBillId(bills),
                        fileName,
                        mimeType,
                        bytes.length,
                        amount,
                        uploadedAt,
                        content));
            }
        } else if (input.billAmount() != null) {
            double amount = requireBillAmount(input.billAmount(), false);
            if (amount > 0) {
                bills.add(new VendorBill(
                        nextBillId(bills),
                        "Manual bill amount",
                        "",
                        0L,
                        amount,
                        nowIso(),
                        ""));
            }
        }
        if (bills.size() > MAX_BILLS_PER_VENDOR) {
            throw new InvalidFilterException(
                    "A vendor can have up to " + MAX_BILLS_PER_VENDOR + " bills.");
        }
        return List.copyOf(bills);
    }

    private static double requireBillAmount(Double amount, boolean requiredForFile) {
        if (amount == null) {
            if (requiredForFile) {
                throw new InvalidFilterException("Please enter the bill amount.");
            }
            return 0.0;
        }
        if (!Double.isFinite(amount) || amount < 0 || amount > MAX_BILL_AMOUNT) {
            throw new InvalidFilterException("Please enter a valid bill amount.");
        }
        if (requiredForFile && amount <= 0) {
            throw new InvalidFilterException("Bill amount must be greater than zero.");
        }
        return roundMoney(amount);
    }

    private static byte[] decodeBillContent(String raw) {
        if (isBlank(raw)) {
            throw new InvalidFilterException("Bill file is required.");
        }
        String value = raw;
        if (value.startsWith("data:")) {
            int comma = value.indexOf(',');
            if (comma < 0) {
                throw new InvalidFilterException(
                        "Bill file could not be read. Please upload it again.");
            }
            value = value.substring(comma + 1);
        }
        try {
            return Base64.getMimeDecoder().decode(value);
        } catch (IllegalArgumentException ex) {
            throw new InvalidFilterException(
                    "Bill file could not be read. Please upload it again.");
        }
    }

    private static String nextBillId(List<VendorBill> existing) {
        for (int attempt = 0; attempt < 10; attempt++) {
            String id = "BILL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            boolean exists = existing.stream().anyMatch(bill -> bill.id().equals(id));
            if (!exists) {
                return id;
            }
        }
        return "BILL-" + System.currentTimeMillis();
    }

    /**
     * Returns the stored bill file for a vendor, or null when the vendor or
     * bill file does not exist.
     */
    @Transactional(readOnly = true)
    public VendorBillFile findBillFile(String vendorId, String billId) {
        if (isBlank(vendorId) || isBlank(billId)) {
            return null;
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT __mongo_raw
                FROM dbo.Vendors
                WHERE _id = ?
                """, vendorId);
        if (rows.isEmpty()) {
            return null;
        }
        VendorProfile profile = parseProfile(value(rows.get(0), "__mongo_raw"));
        for (VendorBill bill : profile.bills()) {
            if (!bill.id().equals(billId) || isBlank(bill.contentBase64())) {
                continue;
            }
            try {
                return new VendorBillFile(
                        bill.fileName(),
                        isBlank(bill.mimeType())
                                ? "application/octet-stream"
                                : bill.mimeType(),
                        decodeBillContent(bill.contentBase64()));
            } catch (InvalidFilterException ex) {
                return null;
            }
        }
        return null;
    }

    private static double roundMoney(double value) {
        if (!Double.isFinite(value)) {
            return 0.0;
        }
        return Math.round(value * 100.0) / 100.0;
    }

    private boolean profileValueExists(String jsonPath, String value, String excludeId) {
        String sql = "SELECT COUNT(*) FROM dbo.Vendors WHERE ISJSON(__mongo_raw) = 1 "
                + "AND UPPER(LTRIM(RTRIM(ISNULL(JSON_VALUE(__mongo_raw, '"
                + jsonPath + "'), '')))) = UPPER(?) AND _id <> ?";
        Integer duplicates = jdbc.queryForObject(
                sql, Integer.class, value, nullToEmpty(excludeId));
        return duplicates != null && duplicates > 0;
    }

    /**
     * A bank account is identified by the normalized account number together
     * with its IFSC. Returns the vendor already using that pair so the caller
     * can reject a new vendor and tell the user which existing vendor to reuse.
     */
    private BankAccountOwner findBankAccountOwner(String bankAccount,
                                                  String ifsc,
                                                  String excludeId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT TOP 1 _id, VendorId, VendorName
                FROM dbo.Vendors
                WHERE ISJSON(__mongo_raw) = 1
                  AND LTRIM(RTRIM(ISNULL(JSON_VALUE(__mongo_raw, '$.bankAccountNumber'), ''))) = ?
                  AND UPPER(LTRIM(RTRIM(ISNULL(JSON_VALUE(__mongo_raw, '$.ifscCode'), '')))) = UPPER(?)
                  AND _id <> ?
                ORDER BY _id
                """, bankAccount, ifsc, nullToEmpty(excludeId));
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        return new BankAccountOwner(
                value(row, "_id"),
                value(row, "VendorId"),
                value(row, "VendorName"));
    }

    private static String bankAccountDuplicateMessage(String bankAccount,
                                                      String ifsc,
                                                      BankAccountOwner owner) {
        String ownerName = owner.vendorName();
        String vendorId = owner.vendorId();
        String label;
        if (!ownerName.isEmpty() && !vendorId.isEmpty()) {
            label = ownerName + " (" + vendorId + ")";
        } else if (!ownerName.isEmpty()) {
            label = ownerName;
        } else if (!vendorId.isEmpty()) {
            label = vendorId;
        } else {
            label = "another vendor";
        }
        return "Bank account " + bankAccount + " with IFSC " + ifsc
                + " is already registered to " + label
                + ". Use the existing vendor to add the bill.";
    }

    private ExistingVendor loadExisting(String id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT VendorName, L1Id, L1Name, L2Id, L2Name, L3Id, L3Name,
                       L4Id, L4Name, __mongo_raw
                FROM dbo.Vendors
                WHERE _id = ?
                """, id);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        String raw = value(row, "__mongo_raw");
        return new ExistingVendor(
                value(row, "VendorName"),
                value(row, "L1Id"), value(row, "L1Name"),
                value(row, "L2Id"), value(row, "L2Name"),
                value(row, "L3Id"), value(row, "L3Name"),
                value(row, "L4Id"), value(row, "L4Name"),
                raw,
                parseProfile(raw));
    }

    private LocationValues resolveLocation(AdminVendorInput input, ExistingVendor existing) {
        String countryIn = clean(input.country());
        String unitIn = clean(input.unit());
        String squadIn = clean(input.squad());
        String territoryIn = clean(input.territory());

        boolean legacyPairUnchanged = existing != null
                && !squadIn.isEmpty()
                && equalsIgnoreCase(existing.l3Name(), squadIn)
                && equalsIgnoreCase(existing.l4Name(), territoryIn);

        GeoRow countryRow = countryIn.isEmpty() ? null : findCountry(countryIn);
        GeoRow unitRow = unitIn.isEmpty() ? null : findUnit(unitIn);
        GeoRow squadRow = squadIn.isEmpty() ? null : findSquad(squadIn);
        GeoRow territoryRow = territoryIn.isEmpty() ? null : findTerritory(territoryIn, squadIn);

        boolean preserveSquad = false;
        boolean preserveTerritory = false;
        if (legacyPairUnchanged) {
            if (squadRow == null) {
                squadRow = findSquad(existing.l3Name());
            }
            if (squadRow == null) {
                preserveSquad = true;
            }
            if (territoryRow == null) {
                territoryRow = findTerritory(territoryIn, existing.l3Name());
            }
            if (territoryRow == null) {
                preserveTerritory = true;
            }
        }

        if (territoryRow != null && squadRow == null) {
            squadRow = findSquad(territoryRow.parentName());
        }
        if (squadRow != null && unitRow == null && unitIn.isEmpty()) {
            unitRow = findUnit(squadRow.parentName());
        }
        if (unitRow != null && countryRow == null && countryIn.isEmpty()) {
            countryRow = findCountry(unitRow.parentName());
        }

        if (!countryIn.isEmpty() && countryRow == null) {
            throw new InvalidFilterException("Please select a valid Country.");
        }
        if (!unitIn.isEmpty() && unitRow == null) {
            throw new InvalidFilterException("Please select a valid Unit.");
        }
        if (!squadIn.isEmpty() && squadRow == null && !preserveSquad) {
            throw new InvalidFilterException("Please select a valid Squad.");
        }
        if (!territoryIn.isEmpty() && territoryRow == null && !preserveTerritory) {
            throw new InvalidFilterException("Please select a valid Territory"
                    + (squadIn.isEmpty() ? "." : " for " + squadIn + "."));
        }

        if (countryRow != null && unitRow != null
                && !equalsIgnoreCase(unitRow.parentName(), countryRow.name())) {
            throw new InvalidFilterException(
                    "Please select a valid Unit for " + countryRow.name() + ".");
        }
        if (unitRow != null && squadRow != null
                && !equalsIgnoreCase(squadRow.parentName(), unitRow.name())) {
            throw new InvalidFilterException(
                    "Please select a valid Squad for " + unitRow.name() + ".");
        }
        if (squadRow != null && territoryRow != null
                && !equalsIgnoreCase(territoryRow.parentName(), squadRow.name())) {
            throw new InvalidFilterException(
                    "Please select a valid Territory for " + squadRow.name() + ".");
        }

        String l1Id = countryRow == null ? "" : nullToEmpty(countryRow.id());
        String l1Name = countryRow == null ? "" : nullToEmpty(countryRow.name());
        String l2Id = unitRow == null ? "" : nullToEmpty(unitRow.id());
        String l2Name = unitRow == null ? "" : nullToEmpty(unitRow.name());
        String l3Id;
        String l3Name;
        if (squadRow != null) {
            l3Id = nullToEmpty(squadRow.id());
            l3Name = nullToEmpty(squadRow.name());
        } else if (preserveSquad) {
            l3Id = nullToEmpty(existing.l3Id());
            l3Name = nullToEmpty(existing.l3Name());
        } else {
            l3Id = "";
            l3Name = "";
        }
        String l4Id;
        String l4Name;
        if (territoryRow != null) {
            l4Id = nullToEmpty(territoryRow.id());
            l4Name = nullToEmpty(territoryRow.name());
        } else if (preserveTerritory) {
            l4Id = nullToEmpty(existing.l4Id());
            l4Name = nullToEmpty(existing.l4Name());
        } else {
            l4Id = "";
            l4Name = "";
        }
        return new LocationValues(l1Id, l1Name, l2Id, l2Name, l3Id, l3Name, l4Id, l4Name);
    }

    private GeoRow findCountry(String name) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT TOP 1 L1Id, L1Name FROM dbo.L1
                WHERE LOWER(LTRIM(RTRIM(L1Name))) = LOWER(?)
                """, name);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        return new GeoRow(value(row, "L1Id"), value(row, "L1Name"), "", "");
    }

    private GeoRow findUnit(String name) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT TOP 1 L2Id, L2Name, L1Id, L1Name FROM dbo.L2
                WHERE LOWER(LTRIM(RTRIM(L2Name))) = LOWER(?)
                """, name);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        return new GeoRow(
                value(row, "L2Id"), value(row, "L2Name"),
                value(row, "L1Id"), value(row, "L1Name"));
    }

    private GeoRow findSquad(String name) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT TOP 1 L3Id, L3Name, L2Id, L2Name FROM dbo.L3
                WHERE LOWER(LTRIM(RTRIM(L3Name))) = LOWER(?)
                """, name);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        return new GeoRow(
                value(row, "L3Id"), value(row, "L3Name"),
                value(row, "L2Id"), value(row, "L2Name"));
    }

    private GeoRow findTerritory(String name, String squad) {
        List<Map<String, Object>> rows;
        if (isBlank(squad)) {
            rows = jdbc.queryForList("""
                    SELECT TOP 1 L4Id, L4Name, L3Id, L3Name FROM dbo.L4
                    WHERE LOWER(LTRIM(RTRIM(L4Name))) = LOWER(?)
                    """, name);
        } else {
            rows = jdbc.queryForList("""
                    SELECT TOP 1 L4Id, L4Name, L3Id, L3Name FROM dbo.L4
                    WHERE LOWER(LTRIM(RTRIM(L4Name))) = LOWER(?)
                      AND LOWER(LTRIM(RTRIM(L3Name))) = LOWER(?)
                    """, name, squad);
        }
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        return new GeoRow(
                value(row, "L4Id"), value(row, "L4Name"),
                value(row, "L3Id"), value(row, "L3Name"));
    }

    private String nextRowKey() {
        Integer max = jdbc.queryForObject(
                "SELECT MAX(TRY_CAST(LTRIM(RTRIM(_id)) AS INT)) FROM dbo.Vendors", Integer.class);
        if (max != null) {
            return String.valueOf(max + 1);
        }
        String key;
        do {
            key = String.valueOf(System.currentTimeMillis())
                    + String.format("%03d", ThreadLocalRandom.current().nextInt(0, 1000));
        } while (key.length() < 16);
        return key;
    }

    private String nextVendorId() {
        Integer max = jdbc.queryForObject("""
                SELECT MAX(TRY_CAST(SUBSTRING(LTRIM(RTRIM(VendorId)), 4, 20) AS INT))
                FROM dbo.Vendors
                WHERE LTRIM(RTRIM(VendorId)) LIKE 'VID%'
                """, Integer.class);
        int next = (max == null ? 0 : max) + 1;
        return String.format("VID%05d", next);
    }

    private static String value(Map<String, Object> row, String key) {
        Object raw = row.get(key);
        return raw == null ? "" : String.valueOf(raw).trim();
    }

    private static String jsonText(JsonNode node, String key) {
        JsonNode child = node.get(key);
        if (child == null || child.isNull()) {
            return null;
        }
        return trimToNull(child.asText());
    }

    private static String keyOf(String value) {
        return clean(value).toLowerCase(Locale.ROOT);
    }

    private static GeoRow lookupByMap(Map<String, GeoRow> map, String key) {
        String normalized = keyOf(key);
        return normalized.isEmpty() ? null : map.get(normalized);
    }

    private static void addUniqueName(Map<String, String> target, String value) {
        String trimmed = clean(value);
        if (trimmed.isEmpty()) return;
        target.putIfAbsent(keyOf(trimmed), trimmed);
    }

    private static List<String> sortedNames(Map<String, String> names) {
        return names.values().stream()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    private static String firstPrimary(String detail, List<String> options) {
        String trimmed = clean(detail);
        if (!trimmed.isEmpty()) return trimmed;
        return options != null && options.size() == 1 ? options.get(0) : null;
    }

    private static String require(String value, String message) {
        String trimmed = clean(value);
        if (trimmed.isEmpty()) {
            throw new InvalidFilterException(message);
        }
        return trimmed;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean equalsIgnoreCase(String left, String right) {
        return nullToEmpty(left).trim().equalsIgnoreCase(nullToEmpty(right).trim());
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String nowIso() {
        return OffsetDateTime.now().format(NOW_FORMAT);
    }

    static record VendorBill(
            String id,
            String fileName,
            String mimeType,
            long sizeBytes,
            double amount,
            String uploadedAt,
            String contentBase64
    ) {
        VendorBillDto toDto() {
            return new VendorBillDto(
                    id,
                    fileName,
                    mimeType,
                    sizeBytes,
                    amount,
                    uploadedAt,
                    !isBlank(contentBase64));
        }

        private static boolean isBlank(String value) {
            return value == null || value.isBlank();
        }
    }

    public record VendorBillFile(String fileName, String mimeType, byte[] bytes) {
    }

    static record VendorProfile(
            boolean extended,
            String serviceTypeName,
            String mobile,
            String address,
            String bankAccountNumber,
            String ifscCode,
            String bankName,
            String panNumber,
            String gstNumber,
            String legacyRaw,
            List<VendorBill> bills
    ) {
        static final VendorProfile EMPTY = new VendorProfile(
                false, null, null, null, null, null, null, null, null, null, List.of());
    }

    private record GeoRow(String id, String name, String parentId, String parentName) {
    }

    private record LocationValues(
            String l1Id,
            String l1Name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name
    ) {
    }

    private record BankAccountOwner(String id, String vendorId, String vendorName) {
    }

    private record ExistingVendor(
            String vendorName,
            String l1Id,
            String l1Name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name,
            String raw,
            VendorProfile profile
    ) {
    }
}
