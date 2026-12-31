package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileExpenseDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * Mobile expense detail, multi-item submit (create/edit with bill proofs),
 * supervisor approve/reject, settings and local proof serving.
 *
 * <p>All claims stay in the existing dbo.Expense table; the legacy text
 * columns store ISO dates, JSON payloads and local proof references.</p>
 */
@Service
public class MobileExpenseService {

    private static final String FEATURE_ID = "FT0031";
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter API_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter LEGACY_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter MONTH_YEAR =
            DateTimeFormatter.ofPattern("MMM-yy", Locale.ENGLISH);
    private static final DateTimeFormatter NOW =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final Pattern AMOUNT_PATTERN = Pattern.compile("^[0-9]+(\\.[0-9]{1,2})?$");
    private static final int MAX_ITEMS = 10;
    private static final int MAX_REMARKS = 500;
    private static final BigDecimal BILL_REQUIRED_FROM = new BigDecimal("500");
    private static final int BILL_REQUIRED_FROM_VALUE = 500;

    private final JdbcTemplate jdbc;
    private final RbacService rbacService;
    private final ExpenseWindowSettingsService windowSettings;
    private final ExpenseProofStorageService proofStorage;
    private final ObjectMapper objectMapper;

    public MobileExpenseService(
            JdbcTemplate jdbc,
            RbacService rbacService,
            ExpenseWindowSettingsService windowSettings,
            ExpenseProofStorageService proofStorage,
            ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.rbacService = rbacService;
        this.windowSettings = windowSettings;
        this.proofStorage = proofStorage;
        this.objectMapper = objectMapper;
    }

    /* ------------------------------------------------------------------ */
    /* Settings                                                            */
    /* ------------------------------------------------------------------ */

    @Transactional(readOnly = true)
    public MobileExpenseDto.Settings settings(String username) {
        String normalized = trimToEmpty(username);
        if (normalized.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        Actor actor = loadActor(normalized);
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(normalized);
        String tenantId = firstNonBlank(text(permissions.tenantId()), actor.tenantId());
        ExpenseWindowSettingsService.WindowSettings window =
                windowSettings.windowForTenant(tenantId);
        return new MobileExpenseDto.Settings(
                window.addWindowDays(),
                window.editWindowDays(),
                ExpenseProofStorageService.MAX_PROOFS,
                BILL_REQUIRED_FROM_VALUE);
    }

    /* ------------------------------------------------------------------ */
    /* Detail                                                              */
    /* ------------------------------------------------------------------ */

    @Transactional(readOnly = true)
    public MobileExpenseDto.Detail detail(String username, String expenseId) {
        EffectivePermissionsDto permissions = requireFeature(username, FEATURE_ID, false);
        Actor actor = loadActor(username);
        ExpenseRecord row = loadExpense(trimToEmpty(expenseId));

        boolean owner = isOwner(actor.username(), row);
        boolean supervisor = sameUser(actor.username(), row.supervisorUserName());
        if (!owner && !supervisor) {
            throw new ForbiddenException("You do not have access to this expense claim.");
        }

        String tenantId = firstNonBlank(
                text(permissions.tenantId()), row.tenantId(), actor.tenantId());
        ExpenseWindowSettingsService.WindowSettings window = windowSettings.windowForTenant(tenantId);
        int editWindowDays = window.editWindowDays();

        List<ParsedItem> parsedItems = resolveItems(row);
        BigDecimal itemsSum = BigDecimal.ZERO;
        for (ParsedItem item : parsedItems) {
            itemsSum = itemsSum.add(item.amount());
        }
        BigDecimal legacyAmount = legacyAmount(row);
        BigDecimal totalAmount = itemsSum.compareTo(BigDecimal.ZERO) > 0 ? itemsSum : legacyAmount;

        List<MobileExpenseDto.ExpenseItem> items = new ArrayList<>();
        for (ParsedItem item : parsedItems) {
            items.add(new MobileExpenseDto.ExpenseItem(
                    item.expenseTypeId(),
                    item.expenseType(),
                    item.expenseSubTypeId(),
                    item.expenseSubType(),
                    item.amount().doubleValue(),
                    item.proofs()));
        }

        List<String> proofs = collectProofs(row);
        List<MobileExpenseDto.ApprovalStep> approvalHistory = parseApprovalHistory(row.approvalHistory());
        MobileExpenseDto.ActivityInfo activity = activityInfo(row);

        String status = trimToEmpty(row.status());
        boolean pending = "0".equals(status);
        boolean hasWrite = hasWrite(permissions, FEATURE_ID);
        boolean canApprove = supervisor && pending && hasWrite;

        LocalDate today = LocalDate.now(ZONE);
        LocalDate claimedDate = parseDateValue(row.claimedOn());
        boolean canEdit = owner && pending && claimedDate != null
                && !claimedDate.isAfter(today)
                && ChronoUnit.DAYS.between(claimedDate, today) <= editWindowDays;
        String editWindowEndsOn = owner && pending && claimedDate != null
                ? claimedDate.plusDays(editWindowDays).format(API_DATE)
                : null;

        String claimedOn = claimedDate != null
                ? claimedDate.format(API_DATE)
                : trimToEmpty(row.claimedOn());

        return new MobileExpenseDto.Detail(
                row.id(),
                row.userName(),
                text(defaultIfBlank(row.firstName(), trimToEmpty(row.userName()))),
                detailExpenseType(row, parsedItems),
                formatAmountText(totalAmount),
                claimedOn,
                status,
                expenseStatusLabel(status),
                text(row.remarks()),
                text(row.supervisorUserName()),
                items,
                proofs,
                activity,
                approvalHistory,
                text(row.approvalRemarks()),
                canApprove,
                canEdit,
                editWindowEndsOn);
    }

    /* ------------------------------------------------------------------ */
    /* Submit (create / edit with multipart bill photos)                   */
    /* ------------------------------------------------------------------ */

    @Transactional
    public MobileWorkspaceDto.MutationResult submit(
            String username,
            String expenseId,
            String itemsJson,
            String expenseDate,
            String remarks,
            String activityId,
            String keepProofs,
            MultipartFile[] billPhotos) {
        EffectivePermissionsDto permissions = requireFeature(username, FEATURE_ID, true);
        Actor actor = loadActor(username);
        String tenantId = resolveTenant(permissions, actor);
        String tenantName = resolveTenantName(permissions, actor, tenantId);
        ExpenseWindowSettingsService.WindowSettings window = windowSettings.windowForTenant(tenantId);

        String editId = trimToEmpty(expenseId);
        boolean edit = !editId.isEmpty();
        ExpenseRecord existing = null;
        if (edit) {
            existing = loadExpense(editId);
            if (!isOwner(actor.username(), existing)) {
                throw new ForbiddenException("You can only edit your own expense claims.");
            }
            if (!"0".equals(trimToEmpty(existing.status()))) {
                throw new InvalidFilterException("Only pending expenses can be edited.");
            }
            requireWithinEditWindow(existing, window.editWindowDays(),
                    "This expense can no longer be edited.");
        }

        List<ResolvedSubmitItem> items = resolveSubmitItems(itemsJson, tenantId);
        BigDecimal total = BigDecimal.ZERO;
        for (ResolvedSubmitItem item : items) {
            total = total.add(item.amount());
        }
        total = total.setScale(2, RoundingMode.HALF_UP);

        LocalDate claimedDate = parseAndValidateExpenseDate(expenseDate, window.addWindowDays());
        String remarksText = validateRemarks(remarks);
        String activityIdText = trimToEmpty(activityId);

        LinkedActivityRow linkedActivity = null;
        if (!activityIdText.isEmpty()) {
            linkedActivity = loadLinkedActivity(activityIdText, actor.username(), tenantId);
            List<String> duplicates = jdbc.query("""
                    SELECT TOP 1 _id FROM dbo.Expense
                    WHERE CreatedBy = ? AND ActivityLocalId = ? AND _id <> ?
                    ORDER BY CreatedDate DESC
                    """, (rs, rowNum) -> rs.getString("_id"),
                    actor.username(), linkedActivity.generalLocalId(),
                    edit ? existing.id() : "");
            if (!duplicates.isEmpty()) {
                return new MobileWorkspaceDto.MutationResult(
                        duplicates.get(0), "Expense already added for this activity.");
            }
        }

        MultipartFile[] newFiles = billPhotos == null ? new MultipartFile[0] : billPhotos;
        proofStorage.validate(newFiles);
        int newFileCount = countFiles(newFiles);
        List<String> existingProofs = edit ? collectProofs(existing) : List.of();
        List<String> keptProofs = edit ? resolveKeptProofs(keepProofs, existingProofs) : List.of();
        int totalProofs = keptProofs.size() + newFileCount;
        if (totalProofs > ExpenseProofStorageService.MAX_PROOFS) {
            throw new InvalidFilterException("A maximum of 3 bill photos is allowed.");
        }
        if (total.compareTo(BILL_REQUIRED_FROM) >= 0 && totalProofs < 1) {
            throw new InvalidFilterException(
                    "A bill photo is required for expenses of 500 or more.");
        }

        String expenseJson = expenseListJson(items);
        String typeName = items.get(0).expenseType();
        String typeId = items.get(0).expenseTypeId();
        String totalText = formatAmountText(total);
        String claimedOn = claimedDate.format(API_DATE) + "T00:00:00.000+0000";
        String month = String.valueOf(claimedDate.getMonthValue());
        String year = String.valueOf(claimedDate.getYear());
        String monthYear = claimedDate.format(MONTH_YEAR).toUpperCase(Locale.ROOT);
        String now = now();

        List<String> newUrls = proofStorage.storeAll(newFiles);
        List<String> finalProofs = new ArrayList<>(keptProofs);
        finalProofs.addAll(newUrls);
        try {
            if (!edit) {
                String id = newId();
                String localId = UUID.randomUUID().toString();
                jdbc.update("""
                        INSERT INTO dbo.Expense
                        (_id, ExpenseLocalId, UserName, FirstName, ExpenseType, ExpenseTypeId,
                         ExpenseAmount, TotalExpenseAmount, ExpenseClaimedOn, ExpenseApprovalstatus,
                         ExpenseRemarks, SupervisorUserName, ExpenseList,
                         Activity, ActivityValue, GeneralActivity, GeneralActivityValue,
                         ActivityLocalId, ActivityType, ActivityDetails, DateOfGeneralActivity,
                         GeneralActivityVillage, GeneralActivityFarmersCount, GeneralActivityRemarks,
                         BrandValue, CropValue, Month, Year, MonthYear,
                         TotalBillProof1, TotalBillProof2, TotalBillProof3,
                         CreatedBy, CreatedDate, LocalCreatedDate, UpdatedBy, UpdatedDate,
                         L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                         TenantId, TenantName)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, '0',
                                ?, ?, ?,
                                ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                                ?, ?, ?,
                                ?, ?, ?,
                                ?, ?, ?, '', '',
                                ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                                ?, ?)
                        """,
                        id, localId, actor.username(), actor.firstName(), typeName, typeId,
                        totalText, totalText, claimedOn,
                        remarksText, actor.supervisorId(), expenseJson,
                        activityValue(linkedActivity, 1),
                        activityValue(linkedActivity, 2),
                        activityValue(linkedActivity, 3),
                        activityValue(linkedActivity, 4),
                        activityValue(linkedActivity, 5),
                        activityValue(linkedActivity, 6),
                        activityValue(linkedActivity, 7),
                        activityValue(linkedActivity, 8),
                        activityValue(linkedActivity, 9),
                        activityValue(linkedActivity, 10),
                        activityValue(linkedActivity, 11),
                        activityValue(linkedActivity, 12),
                        activityValue(linkedActivity, 13),
                        month, year, monthYear,
                        proofAt(finalProofs, 0), proofAt(finalProofs, 1), proofAt(finalProofs, 2),
                        actor.username(), now, now,
                        actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                        actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                        actor.l5Id(), actor.l5Name(),
                        tenantId, tenantName);
                return new MobileWorkspaceDto.MutationResult(
                        id,
                        linkedActivity == null
                                ? "Expense submitted successfully."
                                : "Expense added for the activity successfully.");
            }
            updateExpense(
                    existing.id(), expenseJson, totalText, typeName, typeId, claimedOn,
                    remarksText, finalProofs, month, year, monthYear,
                    actor.username(), now, linkedActivity);
            return new MobileWorkspaceDto.MutationResult(
                    existing.id(), "Expense updated successfully.");
        } catch (RuntimeException ex) {
            proofStorage.deleteUrls(newUrls);
            throw ex;
        }
    }

    private void updateExpense(
            String id,
            String expenseJson,
            String totalText,
            String typeName,
            String typeId,
            String claimedOn,
            String remarksText,
            List<String> proofs,
            String month,
            String year,
            String monthYear,
            String actorUsername,
            String now,
            LinkedActivityRow linkedActivity) {
        StringBuilder sql = new StringBuilder("""
                UPDATE dbo.Expense
                SET ExpenseList = ?, ExpenseAmount = ?, TotalExpenseAmount = ?,
                    ExpenseType = ?, ExpenseTypeId = ?, ExpenseClaimedOn = ?, ExpenseRemarks = ?,
                    TotalBillProof1 = ?, TotalBillProof2 = ?, TotalBillProof3 = ?,
                    ExpenseProof1 = NULL, ExpenseProof2 = NULL,
                    Month = ?, Year = ?, MonthYear = ?, UpdatedBy = ?, UpdatedDate = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(expenseJson);
        args.add(totalText);
        args.add(totalText);
        args.add(typeName);
        args.add(typeId);
        args.add(claimedOn);
        args.add(remarksText);
        args.add(proofAt(proofs, 0));
        args.add(proofAt(proofs, 1));
        args.add(proofAt(proofs, 2));
        args.add(month);
        args.add(year);
        args.add(monthYear);
        args.add(actorUsername);
        args.add(now);
        if (linkedActivity != null) {
            sql.append("""
                    , Activity = ?, ActivityValue = ?, GeneralActivity = ?, GeneralActivityValue = ?,
                      ActivityLocalId = ?, ActivityType = ?, ActivityDetails = ?, DateOfGeneralActivity = ?,
                      GeneralActivityVillage = ?, GeneralActivityFarmersCount = ?, GeneralActivityRemarks = ?,
                      BrandValue = ?, CropValue = ?
                    """);
            for (int column = 1; column <= 13; column++) {
                args.add(activityValue(linkedActivity, column));
            }
        }
        sql.append(" WHERE _id = ?");
        args.add(id);
        jdbc.update(sql.toString(), args.toArray());
    }

    /* ------------------------------------------------------------------ */
    /* Approve / reject                                                    */
    /* ------------------------------------------------------------------ */

    @Transactional
    public MobileWorkspaceDto.MutationResult approve(String username, String expenseId, String remarks) {
        return review(username, expenseId, remarks, true);
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult reject(String username, String expenseId, String remarks) {
        return review(username, expenseId, remarks, false);
    }

    private MobileWorkspaceDto.MutationResult review(
            String username, String expenseId, String remarks, boolean approve) {
        requireFeature(username, FEATURE_ID, true);
        Actor actor = loadActor(username);
        ExpenseRecord row = loadExpense(trimToEmpty(expenseId));
        if (!sameUser(actor.username(), row.supervisorUserName())) {
            throw new ForbiddenException("Only the assigned supervisor can review this claim.");
        }
        if (!"0".equals(trimToEmpty(row.status()))) {
            throw new InvalidFilterException(approve
                    ? "Only pending claims can be approved."
                    : "Only pending claims can be rejected.");
        }
        String remarksText = validateReviewRemarks(remarks);
        int statusCode = approve ? 1 : 2;
        String approvedBy = displayName(actor);
        String approvedDate = OffsetDateTime.now(ZoneOffset.UTC).format(NOW);
        BigDecimal total = resolveTotalAmount(row);
        String history = appendApprovalHistory(
                row.approvalHistory(), statusCode, total, remarksText, approvedBy, approvedDate);
        String now = now();
        jdbc.update("""
                UPDATE dbo.Expense
                SET ExpenseApprovalstatus = ?, ApprovedBy = ?, ApprovedDate = ?,
                    ApprovalRemarks = ?, ApprovalHistory = ?, UpdatedBy = ?, UpdatedDate = ?
                WHERE _id = ?
                """,
                String.valueOf(statusCode), approvedBy, approvedDate, remarksText, history,
                actor.username(), now, row.id());
        return new MobileWorkspaceDto.MutationResult(
                row.id(),
                approve ? "Expense approved successfully." : "Expense rejected successfully.");
    }

    /* ------------------------------------------------------------------ */
    /* Local proof serving                                                 */
    /* ------------------------------------------------------------------ */

    @Transactional(readOnly = true)
    public Resource proof(String username, String fileName) {
        requireFeature(username, FEATURE_ID, false);
        return proofStorage.load(fileName);
    }

    /**
     * Serves a stored bill photo by its unguessable stored filename. Used by
     * the public media route so mobile image components can load proofs
     * without an Authorization header.
     */
    public Resource proofFile(String fileName) {
        return proofStorage.load(fileName);
    }

    /* ------------------------------------------------------------------ */
    /* Submit helpers                                                      */
    /* ------------------------------------------------------------------ */

    private List<ResolvedSubmitItem> resolveSubmitItems(String itemsJson, String tenantId) {
        if (isBlank(itemsJson)) {
            throw new InvalidFilterException("At least one expense item is required.");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(itemsJson);
        } catch (Exception ex) {
            throw new InvalidFilterException("Expense items must be a JSON array.");
        }
        if (root == null || !root.isArray()) {
            throw new InvalidFilterException("Expense items must be a JSON array.");
        }
        if (root.isEmpty()) {
            throw new InvalidFilterException("At least one expense item is required.");
        }
        if (root.size() > MAX_ITEMS) {
            throw new InvalidFilterException("A maximum of 10 expense items is allowed.");
        }
        List<ResolvedSubmitItem> items = new ArrayList<>();
        for (JsonNode node : root) {
            if (node == null || !node.isObject()) {
                throw new InvalidFilterException("Each expense item must be an object.");
            }
            String typeId = textValue(node.get("expenseTypeId"));
            String subTypeId = textValue(node.get("expenseSubTypeId"));
            if (typeId == null || subTypeId == null) {
                throw new InvalidFilterException(
                        "Expense type and sub type are required for each item.");
            }
            BigDecimal amount = parseSubmitAmount(node.get("amount"));
            List<ExpenseMasterRow> rows = jdbc.query("""
                    SELECT ExpenseTypeId, ExpenseSubTypeId,
                           COALESCE(
                               NULLIF(LTRIM(RTRIM(CASE WHEN ISJSON(ExpenseType) = 1
                                   THEN JSON_VALUE(ExpenseType, '$.en') ELSE NULL END)), ''),
                               ExpenseTypeId) AS TypeName,
                           COALESCE(
                               NULLIF(LTRIM(RTRIM(CASE WHEN ISJSON(ExpenseSubType) = 1
                                   THEN JSON_VALUE(ExpenseSubType, '$.en') ELSE NULL END)), ''),
                               ExpenseSubTypeId) AS SubTypeName
                    FROM dbo.ExpenseMaster
                    WHERE TenantId = ? AND ExpenseTypeId = ? AND ExpenseSubTypeId = ?
                    """, (rs, rowNum) -> new ExpenseMasterRow(
                    text(rs.getString("ExpenseTypeId")),
                    text(rs.getString("TypeName")),
                    text(rs.getString("ExpenseSubTypeId")),
                    text(rs.getString("SubTypeName"))),
                    tenantId, typeId, subTypeId);
            if (rows.isEmpty()) {
                throw new InvalidFilterException("Selected expense category is not available.");
            }
            ExpenseMasterRow row = rows.get(0);
            items.add(new ResolvedSubmitItem(
                    typeId,
                    defaultIfBlank(row.typeName(), typeId),
                    subTypeId,
                    defaultIfBlank(row.subTypeName(), subTypeId),
                    amount));
        }
        return items;
    }

    private static BigDecimal parseSubmitAmount(JsonNode node) {
        String raw;
        if (node == null || node.isNull() || node.isMissingNode()) {
            raw = "";
        } else if (node.isNumber()) {
            raw = node.asText();
        } else if (node.isTextual()) {
            raw = node.asText().trim();
        } else {
            throw new InvalidFilterException(
                    "Each item amount must be a positive number with up to 2 decimals.");
        }
        if (!AMOUNT_PATTERN.matcher(raw).matches()) {
            throw new InvalidFilterException(
                    "Each item amount must be a positive number with up to 2 decimals.");
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            throw new InvalidFilterException(
                    "Each item amount must be a positive number with up to 2 decimals.");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidFilterException("Each item amount must be greater than zero.");
        }
        return amount;
    }

    private LocalDate parseAndValidateExpenseDate(String value, int addWindowDays) {
        String normalized = trimToEmpty(value);
        if (normalized.isEmpty()) {
            throw new InvalidFilterException("Expense date is required.");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(normalized, API_DATE);
        } catch (DateTimeParseException ex) {
            throw new InvalidFilterException("Expense date must use yyyy-MM-dd.");
        }
        LocalDate today = LocalDate.now(ZONE);
        if (date.isAfter(today)) {
            throw new InvalidFilterException("Expense date cannot be in the future.");
        }
        long days = ChronoUnit.DAYS.between(date, today);
        if (days > addWindowDays) {
            throw new InvalidFilterException(
                    "Expense date is outside the allowed add window (" + addWindowDays + " days).");
        }
        return date;
    }

    private void requireWithinEditWindow(ExpenseRecord row, int editWindowDays, String message) {
        LocalDate claimed = parseDateValue(row.claimedOn());
        LocalDate today = LocalDate.now(ZONE);
        if (claimed == null || claimed.isAfter(today)
                || ChronoUnit.DAYS.between(claimed, today) > editWindowDays) {
            throw new InvalidFilterException(message);
        }
    }

    private static String validateRemarks(String remarks) {
        String normalized = trimToEmpty(remarks);
        if (normalized.length() > MAX_REMARKS) {
            throw new InvalidFilterException("Remarks cannot exceed 500 characters.");
        }
        return normalized;
    }

    private static String validateReviewRemarks(String remarks) {
        String normalized = trimToEmpty(remarks);
        if (normalized.length() > MAX_REMARKS) {
            throw new InvalidFilterException("Remarks cannot exceed 500 characters.");
        }
        return normalized;
    }

    private List<String> resolveKeptProofs(String keepProofs, List<String> existingProofs) {
        if (keepProofs == null || keepProofs.isBlank() || "null".equalsIgnoreCase(keepProofs.trim())) {
            return new ArrayList<>(existingProofs);
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(keepProofs);
        } catch (Exception ex) {
            throw new InvalidFilterException("keepProofs must be a JSON array of proof paths.");
        }
        if (root == null || root.isNull()) {
            return new ArrayList<>(existingProofs);
        }
        if (!root.isArray()) {
            throw new InvalidFilterException("keepProofs must be a JSON array of proof paths.");
        }
        List<String> requested = new ArrayList<>();
        for (JsonNode node : root) {
            if (node == null || !node.isTextual()) {
                throw new InvalidFilterException("keepProofs must be a JSON array of proof paths.");
            }
            String value = trimToEmpty(node.asText());
            if (!value.isEmpty() && !requested.contains(value)) {
                requested.add(value);
            }
        }
        List<String> kept = new ArrayList<>();
        for (String existing : existingProofs) {
            if (requested.contains(existing) && !kept.contains(existing)) {
                kept.add(existing);
            }
        }
        return kept;
    }

    private String expenseListJson(List<ResolvedSubmitItem> items) {
        ArrayNode list = objectMapper.createArrayNode();
        for (ResolvedSubmitItem item : items) {
            ObjectNode node = objectMapper.createObjectNode();
            node.put("ExpenseTypeId", item.expenseTypeId());
            node.putObject("ExpenseType").put("en", item.expenseType());
            node.put("ExpenseSubTypeId", item.expenseSubTypeId());
            node.putObject("ExpenseSubType").put("en", item.expenseSubType());
            node.put("ExpenseAmount", item.amount());
            node.putNull("ExpenseProof1");
            node.putNull("ExpenseProof2");
            list.add(node);
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Expense payload could not be encoded.", ex);
        }
    }

    private LinkedActivityRow loadLinkedActivity(String activityId, String username, String tenantId) {
        List<LinkedActivityRow> rows = jdbc.query("""
                SELECT _id, GeneralLocalId, Activity, ActivityValue,
                       GeneralActivity, GeneralActivityValue, DateOfGeneralActivity,
                       BrandValue, CropValue, GeneralActivityVillage,
                       GeneralActivityFarmersCount, GeneralActivityRemarks, JsonData
                FROM dbo.GeneralActivities
                WHERE _id = ? AND CreatedBy = ? AND TenantId = ? AND Status = 'Completed'
                """, (rs, rowNum) -> new LinkedActivityRow(
                text(rs.getString("_id")),
                text(rs.getString("GeneralLocalId")),
                text(rs.getString("Activity")),
                text(rs.getString("ActivityValue")),
                text(rs.getString("GeneralActivity")),
                text(rs.getString("GeneralActivityValue")),
                text(rs.getString("DateOfGeneralActivity")),
                text(rs.getString("BrandValue")),
                text(rs.getString("CropValue")),
                text(rs.getString("GeneralActivityVillage")),
                text(rs.getString("GeneralActivityFarmersCount")),
                text(rs.getString("GeneralActivityRemarks")),
                text(rs.getString("JsonData"))),
                activityId, username, tenantId);
        if (rows.isEmpty()) {
            throw new ForbiddenException("Activity is not available for this account.");
        }
        LinkedActivityRow row = rows.get(0);
        if (row.generalLocalId() == null) {
            throw new InvalidFilterException("Activity cannot be linked to an expense.");
        }
        return row;
    }

    /**
     * Maps the 13 activity columns written by create/edit in column order:
     * Activity, ActivityValue, GeneralActivity, GeneralActivityValue,
     * ActivityLocalId, ActivityType, ActivityDetails, DateOfGeneralActivity,
     * GeneralActivityVillage, GeneralActivityFarmersCount, GeneralActivityRemarks,
     * BrandValue, CropValue.
     */
    private static String activityValue(LinkedActivityRow activity, int column) {
        if (activity == null) {
            return "";
        }
        return switch (column) {
            case 1 -> defaultIfBlank(activity.activityCode(), "");
            case 2 -> defaultIfBlank(activity.activityValue(), "");
            case 3 -> defaultIfBlank(activity.generalActivityCode(), "");
            case 4 -> defaultIfBlank(activity.generalActivityValue(), "");
            case 5 -> defaultIfBlank(activity.generalLocalId(), "");
            case 6 -> defaultIfBlank(activity.generalActivityValue(), "");
            case 7 -> defaultIfBlank(activity.jsonData(), "{}");
            case 8 -> defaultIfBlank(activity.activityDate(), "");
            case 9 -> defaultIfBlank(activity.village(), "");
            case 10 -> defaultIfBlank(activity.farmersCount(), "");
            case 11 -> defaultIfBlank(activity.remarks(), "");
            case 12 -> defaultIfBlank(activity.brandValue(), "");
            case 13 -> defaultIfBlank(activity.cropValue(), "");
            default -> "";
        };
    }

    private static int countFiles(MultipartFile[] files) {
        if (files == null) {
            return 0;
        }
        int count = 0;
        for (MultipartFile file : files) {
            if (file != null) {
                count++;
            }
        }
        return count;
    }

    /* ------------------------------------------------------------------ */
    /* Detail parsing helpers                                              */
    /* ------------------------------------------------------------------ */

    private List<ParsedItem> resolveItems(ExpenseRecord row) {
        List<ParsedItem> items = new ArrayList<>(parseExpenseItems(row.expenseList()));
        if (items.isEmpty()) {
            BigDecimal legacy = legacyAmount(row);
            if (!isBlank(row.expenseType()) || !isBlank(row.expenseTypeId())
                    || legacy.compareTo(BigDecimal.ZERO) > 0) {
                items.add(new ParsedItem(
                        text(row.expenseTypeId()),
                        defaultIfBlank(row.expenseType(), ""),
                        null,
                        "",
                        legacy,
                        List.of()));
            }
        }
        return items;
    }

    private List<ParsedItem> parseExpenseItems(String expenseList) {
        List<ParsedItem> items = new ArrayList<>();
        if (isBlank(expenseList)) {
            return items;
        }
        try {
            JsonNode root = objectMapper.readTree(expenseList);
            if (root != null && root.isArray()) {
                for (JsonNode node : root) {
                    if (node == null || !node.isObject()) {
                        continue;
                    }
                    String typeId = textValue(node.get("ExpenseTypeId"));
                    String typeName = localizedText(node.get("ExpenseType"));
                    String subTypeId = textValue(node.get("ExpenseSubTypeId"));
                    String subTypeName = localizedText(node.get("ExpenseSubType"));
                    BigDecimal amount = decimalValue(node.get("ExpenseAmount"));
                    List<String> proofs = new ArrayList<>();
                    addProof(proofs, textValue(node.get("ExpenseProof1")));
                    addProof(proofs, textValue(node.get("ExpenseProof2")));
                    items.add(new ParsedItem(
                            typeId,
                            defaultIfBlank(typeName, defaultIfBlank(typeId, "")),
                            subTypeId,
                            defaultIfBlank(subTypeName, defaultIfBlank(subTypeId, "")),
                            amount,
                            List.copyOf(proofs)));
                }
            }
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
        return items;
    }

    private List<String> collectProofs(ExpenseRecord row) {
        List<String> proofs = new ArrayList<>();
        for (ParsedItem item : parseExpenseItems(row.expenseList())) {
            for (String proof : item.proofs()) {
                addProof(proofs, proof);
            }
        }
        addProof(proofs, row.expenseProof1());
        addProof(proofs, row.expenseProof2());
        addProof(proofs, row.totalBillProof1());
        addProof(proofs, row.totalBillProof2());
        addProof(proofs, row.totalBillProof3());
        return proofs;
    }

    private static BigDecimal legacyAmount(ExpenseRecord row) {
        BigDecimal total = parseDecimal(row.totalExpenseAmount());
        BigDecimal corrected = parseDecimal(row.correctedTotalExpenseAmount());
        BigDecimal max = total.max(corrected).max(BigDecimal.ZERO);
        if (max.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal amount = parseDecimal(row.expenseAmount());
            if (amount.compareTo(BigDecimal.ZERO) > 0) {
                return amount;
            }
        }
        return max;
    }

    private BigDecimal resolveTotalAmount(ExpenseRecord row) {
        BigDecimal sum = BigDecimal.ZERO;
        for (ParsedItem item : resolveItems(row)) {
            sum = sum.add(item.amount());
        }
        return sum.compareTo(BigDecimal.ZERO) > 0 ? sum : legacyAmount(row);
    }

    private static String detailExpenseType(ExpenseRecord row, List<ParsedItem> items) {
        if (!items.isEmpty()) {
            String first = defaultIfBlank(items.get(0).expenseType(),
                    defaultIfBlank(row.expenseType(), "Unspecified"));
            return items.size() > 1 ? first + " +" + (items.size() - 1) : first;
        }
        return defaultIfBlank(row.expenseType(), "Unspecified");
    }

    private List<MobileExpenseDto.ApprovalStep> parseApprovalHistory(String history) {
        if (isBlank(history)) {
            return List.of();
        }
        try {
            JsonNode root = objectMapper.readTree(history);
            if (root == null || !root.isArray()) {
                return List.of();
            }
            List<MobileExpenseDto.ApprovalStep> steps = new ArrayList<>();
            for (JsonNode node : root) {
                if (node == null || !node.isObject()) {
                    continue;
                }
                String status = statusText(node.get("ExpenseApprovalstatus"));
                steps.add(new MobileExpenseDto.ApprovalStep(
                        status,
                        expenseStatusLabel(status),
                        textValue(node.get("ApprovedBy")),
                        rawText(node.get("ApprovedDate")),
                        textValue(node.get("ApprovalRemarks"))));
            }
            return steps;
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private String appendApprovalHistory(
            String existing,
            int statusCode,
            BigDecimal total,
            String remarks,
            String approvedBy,
            String approvedDate) {
        ArrayNode array = objectMapper.createArrayNode();
        if (!isBlank(existing)) {
            try {
                JsonNode root = objectMapper.readTree(existing);
                if (root != null && root.isArray()) {
                    for (JsonNode node : root) {
                        if (node != null && node.isObject()) {
                            array.add(node);
                        }
                    }
                }
            } catch (Exception ignored) {
                // Invalid history is replaced with a fresh array.
            }
        }
        ObjectNode entry = objectMapper.createObjectNode();
        entry.put("ExpenseApprovalstatus", statusCode);
        entry.put("TotalExpenseAmount", total.doubleValue());
        entry.put("ApprovalRemarks", trimToEmpty(remarks));
        entry.put("ApprovedBy", approvedBy);
        entry.put("ApprovedDate", approvedDate);
        array.add(entry);
        try {
            return objectMapper.writeValueAsString(array);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Approval history could not be encoded.", ex);
        }
    }

    private MobileExpenseDto.ActivityInfo activityInfo(ExpenseRecord row) {
        JsonNode details = jsonObject(row.activityDetails());
        String activityName = firstNonBlank(
                jsonScalar(details, "GeneralActivityValue"),
                row.generalActivityValue(),
                row.activityType(),
                jsonScalar(details, "ActivityValue"),
                row.activityValue(),
                row.activity());
        String activityType = firstNonBlank(
                row.activityType(),
                jsonScalar(details, "Activity"),
                jsonScalar(details, "ActivityValue"),
                row.activityValue(),
                row.activity(),
                activityName);
        String activityLocalId = firstNonBlank(
                row.activityLocalId(),
                jsonScalar(details, "GeneralLocalId"));
        String crop = firstNonBlank(
                stripJsonArray(jsonRaw(details, "CropValue")),
                stripJsonArray(row.cropValue()));
        String brand = firstNonBlank(
                stripJsonArray(jsonRaw(details, "BrandValue")),
                stripJsonArray(row.brandValue()));
        String date = normalizeDate(firstNonBlank(
                jsonScalar(details, "DateOfGeneralActivity"),
                row.dateOfGeneralActivity()));
        String village = firstNonBlank(
                jsonScalar(details, "L5Value"),
                jsonScalar(details, "GeneralActivityVillage"),
                row.generalActivityVillage());
        String acres = firstNonBlank(
                jsonScalar(details, "TotalAcres"),
                row.totalAcres());
        String farmersCount = firstNonBlank(
                jsonScalar(details, "GeneralActivityFarmersCount"),
                row.generalActivityFarmersCount());
        String remarks = firstNonBlank(
                jsonScalar(details, "GeneralActivityRemarks"),
                row.generalActivityRemarks());
        if (firstNonBlank(activityLocalId, activityType, activityName, crop, brand, date,
                village, acres, farmersCount, remarks) == null) {
            return null;
        }
        return new MobileExpenseDto.ActivityInfo(
                activityLocalId, activityType, activityName, crop, brand, date,
                village, acres, farmersCount, remarks);
    }

    private JsonNode jsonObject(String raw) {
        if (isBlank(raw)) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            return node != null && node.isObject() ? node : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String jsonScalar(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        return textValue(node.get(field));
    }

    private static String jsonRaw(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.isMissingNode()) {
            return null;
        }
        if (value.isContainerNode()) {
            return text(value.toString());
        }
        return text(value.asText());
    }

    private String stripJsonArray(String raw) {
        String value = text(raw);
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.startsWith("[")) {
            try {
                JsonNode node = objectMapper.readTree(trimmed);
                if (node != null && node.isArray()) {
                    List<String> parts = new ArrayList<>();
                    for (JsonNode element : node) {
                        String part = localizedText(element);
                        if (part != null && !part.isEmpty() && !parts.contains(part)) {
                            parts.add(part);
                        }
                    }
                    return parts.isEmpty() ? null : String.join(", ", parts);
                }
            } catch (Exception ignored) {
                return value;
            }
        } else if (trimmed.startsWith("{")) {
            try {
                JsonNode node = objectMapper.readTree(trimmed);
                String localized = localizedText(node);
                if (localized != null && !localized.isEmpty()) {
                    return localized;
                }
            } catch (Exception ignored) {
                return value;
            }
        }
        return value;
    }

    private static String localizedText(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isObject()) {
            String english = textValue(node.get("en"));
            if (english != null) {
                return english;
            }
            String type = textValue(node.get("ExpenseType"));
            if (type != null) {
                return type;
            }
            return textValue(node.get("value"));
        }
        if (node.isArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonNode element : node) {
                String part = localizedText(element);
                if (part != null && !part.trim().isEmpty() && !parts.contains(part.trim())) {
                    parts.add(part.trim());
                }
            }
            return parts.isEmpty() ? null : String.join(", ", parts);
        }
        return text(node.asText());
    }

    private static String textValue(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isContainerNode()) {
            return null;
        }
        return text(node.asText());
    }

    private static String rawText(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isContainerNode()) {
            return null;
        }
        return text(node.asText());
    }

    private static String statusText(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return "";
        }
        if (node.isNumber()) {
            if (node.isIntegralNumber() || node.canConvertToInt()) {
                return String.valueOf(node.asInt());
            }
            return trimToEmpty(node.asText());
        }
        return trimToEmpty(node.asText());
    }

    private static BigDecimal decimalValue(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return BigDecimal.ZERO;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        return parseDecimal(node.asText(""));
    }

    private static BigDecimal parseDecimal(String value) {
        String raw = trimToEmpty(value).replace(",", ".");
        if (raw.isEmpty()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private static String formatAmountText(BigDecimal value) {
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.scale() < 1) {
            normalized = normalized.setScale(1);
        }
        return normalized.toPlainString();
    }

    private static String proofAt(List<String> proofs, int index) {
        return index < proofs.size() ? proofs.get(index) : null;
    }

    private static void addProof(List<String> proofs, String candidate) {
        String value = text(candidate);
        if (value != null && !proofs.contains(value)) {
            proofs.add(value);
        }
    }

    private static String normalizeDate(String value) {
        String raw = text(value);
        if (raw == null) {
            return null;
        }
        LocalDate parsed = parseDateValue(raw);
        return parsed != null ? parsed.format(API_DATE) : raw;
    }

    private static LocalDate parseDateValue(String value) {
        String raw = text(value);
        if (raw == null) {
            return null;
        }
        String normalized = raw.replace(' ', 'T')
                .replaceFirst("([+-]\\d{2})(\\d{2})$", "$1:$2");
        try {
            return OffsetDateTime.parse(normalized).atZoneSameInstant(ZONE).toLocalDate();
        } catch (DateTimeParseException ignored) {
            // Fall through to offset-free and date-only values.
        }
        try {
            return LocalDateTime.parse(normalized).atZone(ZONE).toLocalDate();
        } catch (DateTimeParseException ignored) {
            // Fall through to a plain ISO date.
        }
        try {
            return LocalDate.parse(raw.substring(0, Math.min(10, raw.length())));
        } catch (DateTimeParseException ignored) {
            // Fall through to legacy dd-MM-yyyy.
        }
        try {
            return LocalDate.parse(raw, LEGACY_DATE);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static String expenseStatusLabel(String status) {
        String normalized = trimToEmpty(status);
        return switch (normalized) {
            case "0" -> "Pending";
            case "1" -> "Approved";
            case "2" -> "Rejected";
            default -> normalized.isEmpty() ? "Unknown" : normalized;
        };
    }

    private static boolean hasWrite(EffectivePermissionsDto permissions, String featureId) {
        if (permissions == null || permissions.permissions() == null) {
            return false;
        }
        return permissions.permissions().stream()
                .anyMatch(feature -> feature.granted()
                        && featureId.equalsIgnoreCase(feature.featureId())
                        && !feature.readOnly());
    }

    /* ------------------------------------------------------------------ */
    /* Row loading / permissions                                           */
    /* ------------------------------------------------------------------ */

    private ExpenseRecord loadExpense(String id) {
        List<ExpenseRecord> rows = jdbc.query("""
                SELECT _id, UserName, FirstName, ExpenseType, ExpenseTypeId, ExpenseList,
                       ExpenseAmount, TotalExpenseAmount, CorrectedTotalExpenseAmount,
                       ExpenseClaimedOn, ExpenseApprovalstatus, ExpenseRemarks,
                       SupervisorUserName, CreatedBy, ApprovalHistory, ApprovalRemarks,
                       ExpenseProof1, ExpenseProof2, TotalBillProof1, TotalBillProof2,
                       TotalBillProof3, Activity, ActivityValue, GeneralActivity,
                       GeneralActivityValue, ActivityLocalId, ActivityType, ActivityDetails,
                       DateOfGeneralActivity, GeneralActivityVillage, GeneralActivityFarmersCount,
                       GeneralActivityRemarks, TotalAcres, CropValue, BrandValue, TenantId
                FROM dbo.Expense
                WHERE _id = ?
                """, (rs, rowNum) -> new ExpenseRecord(
                text(rs.getString("_id")),
                text(rs.getString("UserName")),
                text(rs.getString("FirstName")),
                text(rs.getString("ExpenseType")),
                text(rs.getString("ExpenseTypeId")),
                text(rs.getString("ExpenseList")),
                text(rs.getString("ExpenseAmount")),
                text(rs.getString("TotalExpenseAmount")),
                text(rs.getString("CorrectedTotalExpenseAmount")),
                text(rs.getString("ExpenseClaimedOn")),
                trimToEmpty(rs.getString("ExpenseApprovalstatus")),
                text(rs.getString("ExpenseRemarks")),
                text(rs.getString("SupervisorUserName")),
                text(rs.getString("CreatedBy")),
                text(rs.getString("ApprovalHistory")),
                text(rs.getString("ApprovalRemarks")),
                text(rs.getString("ExpenseProof1")),
                text(rs.getString("ExpenseProof2")),
                text(rs.getString("TotalBillProof1")),
                text(rs.getString("TotalBillProof2")),
                text(rs.getString("TotalBillProof3")),
                text(rs.getString("Activity")),
                text(rs.getString("ActivityValue")),
                text(rs.getString("GeneralActivity")),
                text(rs.getString("GeneralActivityValue")),
                text(rs.getString("ActivityLocalId")),
                text(rs.getString("ActivityType")),
                text(rs.getString("ActivityDetails")),
                text(rs.getString("DateOfGeneralActivity")),
                text(rs.getString("GeneralActivityVillage")),
                text(rs.getString("GeneralActivityFarmersCount")),
                text(rs.getString("GeneralActivityRemarks")),
                text(rs.getString("TotalAcres")),
                text(rs.getString("CropValue")),
                text(rs.getString("BrandValue")),
                text(rs.getString("TenantId"))),
                id);
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Expense not found.");
        }
        return rows.get(0);
    }

    private EffectivePermissionsDto requireFeature(String username, String featureId, boolean write) {
        String normalized = trimToEmpty(username);
        if (normalized.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(normalized);
        if (!permissions.active()) {
            throw new InvalidCredentialsException();
        }
        RbacFeatureDto grant = permissions.permissions() == null ? null
                : permissions.permissions().stream()
                        .filter(feature -> feature.granted()
                                && featureId.equalsIgnoreCase(feature.featureId()))
                        .findFirst()
                        .orElse(null);
        if (grant == null) {
            throw new ForbiddenException("The required feature is not enabled for this account.");
        }
        if (write && grant.readOnly()) {
            throw new ForbiddenException("This feature is read-only for this account.");
        }
        return permissions;
    }

    private static String resolveTenant(EffectivePermissionsDto permissions, Actor actor) {
        String tenantId = text(permissions.tenantId());
        if (tenantId == null) {
            tenantId = actor.tenantId();
        }
        if (tenantId == null) {
            throw new ForbiddenException("The account has no tenant scope.");
        }
        return tenantId;
    }

    private static String resolveTenantName(
            EffectivePermissionsDto permissions, Actor actor, String tenantId) {
        return defaultIfBlank(text(permissions.tenantName()),
                defaultIfBlank(actor.tenantName(), tenantId));
    }

    private static boolean isOwner(String username, ExpenseRecord row) {
        return sameUser(username, row.createdBy()) || sameUser(username, row.userName());
    }

    private static boolean sameUser(String left, String right) {
        String a = trimToEmpty(left);
        String b = trimToEmpty(right);
        return !a.isEmpty() && !b.isEmpty() && a.equalsIgnoreCase(b);
    }

    private static String displayName(Actor actor) {
        String combined = (trimToEmpty(actor.firstName()) + " " + trimToEmpty(actor.lastName())).trim();
        return combined.isEmpty() ? actor.username() : combined;
    }

    private Actor loadActor(String username) {
        List<Actor> rows = jdbc.query("""
                SELECT UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName,
                       L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                       SupervisorId
                FROM dbo.UserDetails
                WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, (rs, rowNum) -> new Actor(
                text(rs.getString("UserName")),
                text(rs.getString("FirstName")),
                text(rs.getString("LastName")),
                text(rs.getString("RoleId")),
                text(rs.getString("RoleName")),
                text(rs.getString("TenantId")),
                text(rs.getString("TenantName")),
                text(rs.getString("L1Id")), text(rs.getString("L1Name")),
                text(rs.getString("L2Id")), text(rs.getString("L2Name")),
                text(rs.getString("L3Id")), text(rs.getString("L3Name")),
                text(rs.getString("L4Id")), text(rs.getString("L4Name")),
                text(rs.getString("L5Id")), text(rs.getString("L5Name")),
                text(rs.getString("SupervisorId"))), username);
        if (rows.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        return rows.get(0);
    }

    /* ------------------------------------------------------------------ */
    /* Generic helpers                                                     */
    /* ------------------------------------------------------------------ */

    private static String newId() {
        return String.valueOf(System.currentTimeMillis())
                + String.format("%05d", ThreadLocalRandom.current().nextInt(0, 100000));
    }

    private static String now() {
        return OffsetDateTime.now().format(NOW);
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static String text(String value) {
        String trimmed = trimToEmpty(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String defaultIfBlank(String value, String fallback) {
        String normalized = trimToEmpty(value);
        return normalized.isEmpty() ? fallback : normalized;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            String normalized = text(value);
            if (normalized != null) {
                return normalized;
            }
        }
        return null;
    }

    private record Actor(
            String username,
            String firstName,
            String lastName,
            String roleId,
            String roleName,
            String tenantId,
            String tenantName,
            String l1Id,
            String l1Name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name,
            String l5Id,
            String l5Name,
            String supervisorId) {
    }

    private record ExpenseMasterRow(
            String typeId, String typeName, String subTypeId, String subTypeName) {
    }

    private record ResolvedSubmitItem(
            String expenseTypeId,
            String expenseType,
            String expenseSubTypeId,
            String expenseSubType,
            BigDecimal amount) {
    }

    private record ParsedItem(
            String expenseTypeId,
            String expenseType,
            String expenseSubTypeId,
            String expenseSubType,
            BigDecimal amount,
            List<String> proofs) {
    }

    private record LinkedActivityRow(
            String id,
            String generalLocalId,
            String activityCode,
            String activityValue,
            String generalActivityCode,
            String generalActivityValue,
            String activityDate,
            String brandValue,
            String cropValue,
            String village,
            String farmersCount,
            String remarks,
            String jsonData) {
    }

    private record ExpenseRecord(
            String id,
            String userName,
            String firstName,
            String expenseType,
            String expenseTypeId,
            String expenseList,
            String expenseAmount,
            String totalExpenseAmount,
            String correctedTotalExpenseAmount,
            String claimedOn,
            String status,
            String remarks,
            String supervisorUserName,
            String createdBy,
            String approvalHistory,
            String approvalRemarks,
            String expenseProof1,
            String expenseProof2,
            String totalBillProof1,
            String totalBillProof2,
            String totalBillProof3,
            String activity,
            String activityValue,
            String generalActivity,
            String generalActivityValue,
            String activityLocalId,
            String activityType,
            String activityDetails,
            String dateOfGeneralActivity,
            String generalActivityVillage,
            String generalActivityFarmersCount,
            String generalActivityRemarks,
            String totalAcres,
            String cropValue,
            String brandValue,
            String tenantId) {
    }
}
