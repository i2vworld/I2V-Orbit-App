package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.exception.InvalidFilterException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mobile demo, expense, activity and leave operations.
 *
 * <p>Every read and write is scoped to the authenticated user and guarded by
 * the effective feature permission. Writes are rejected for read-only grants.
 * Legacy business columns are text, so values are stored in the same ISO text
 * formats used by the existing desktop data.</p>
 */
@Service
public class MobileWorkspaceService {

    private static final DateTimeFormatter API_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter LEGACY_DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter NOW = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final String CP = "CP";
    private static final String SEED = "SEED";

    private final JdbcTemplate jdbc;
    private final RbacService rbacService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public MobileWorkspaceService(JdbcTemplate jdbc, RbacService rbacService) {
        this.jdbc = jdbc;
        this.rbacService = rbacService;
    }

    @Transactional(readOnly = true)
    public MobileWorkspaceDto.DemoPage demos(String username, String source, String search) {
        String normalizedSource = normalizeSource(source);
        String featureId = CP.equals(normalizedSource) ? "FT0029" : "FT0030";
        requireFeature(username, featureId, false);
        Actor actor = loadActor(username);
        String table = CP.equals(normalizedSource) ? "Demos" : "SeedDemos";
        String idColumn = CP.equals(normalizedSource) ? "DemoLocalId" : "SeedDemoLocalId";
        String statusColumn = CP.equals(normalizedSource) ? "DemoStatus" : "SeedDemoStatus";
        String detailsColumn = CP.equals(normalizedSource) ? "DemoDetails" : "SeedDemoDetails";
        String needle = search == null ? "" : search.trim();
        String like = "%" + needle + "%";

        List<MobileWorkspaceDto.DemoRow> rows = jdbc.query("""
                SELECT TOP 100 _id, FarmerName, FarmerMobile, CropValue, BrandName,
                       DateOfDemoActivity, %s, Village, TotalAcres, Expense, CreatedBy
                FROM dbo.%s
                WHERE CreatedBy = ?
                  AND (? = '' OR FarmerName LIKE ? OR FarmerMobile LIKE ?
                       OR CropValue LIKE ? OR BrandName LIKE ?)
                ORDER BY CreatedDate DESC
                """.formatted(statusColumn, table),
                (rs, rowNum) -> new MobileWorkspaceDto.DemoRow(
                        text(rs.getString("_id")),
                        text(rs.getString("FarmerName")),
                        text(rs.getString("FarmerMobile")),
                        text(rs.getString("CropValue")),
                        text(rs.getString("BrandName")),
                        dateOnly(rs.getString("DateOfDemoActivity")),
                        text(rs.getString(statusColumn)),
                        text(rs.getString("Village")),
                        text(rs.getString("TotalAcres")),
                        text(rs.getString("Expense")),
                        text(rs.getString("CreatedBy"))),
                actor.username(), needle, like, like, like, like);

        long demos = count("SELECT COUNT(*) FROM dbo." + table + " WHERE CreatedBy = ?", actor.username());
        long observations = CP.equals(normalizedSource)
                ? count("""
                        SELECT COUNT(*) FROM dbo.Demos
                        WHERE CreatedBy = ?
                          AND (LTRIM(RTRIM(ISNULL(EfficacyValue, ''))) <> ''
                               OR LTRIM(RTRIM(ISNULL(DemoStatus, ''))) NOT IN ('', 'DemoInitiated'))
                        """, actor.username())
                : count("""
                        SELECT COUNT(*) FROM dbo.SeedDemos
                        WHERE CreatedBy = ?
                          AND LTRIM(RTRIM(ISNULL(SeedDemoStatus, ''))) NOT IN ('', 'DemoInitiated')
                        """, actor.username());
        long fieldDays = count("SELECT COUNT(*) FROM dbo.FieldDays WHERE CreatedBy = ?", actor.username());
        Double expenseValue = jdbc.queryForObject(
                "SELECT ISNULL(SUM(TRY_CONVERT(float, Expense)), 0) FROM dbo." + table + " WHERE CreatedBy = ?",
                Double.class, actor.username());
        double expense = expenseValue == null ? 0 : expenseValue;

        return new MobileWorkspaceDto.DemoPage(
                normalizedSource,
                new MobileWorkspaceDto.DemoMetrics(demos, observations, fieldDays, expense),
                rows);
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult createDemo(
            String username, MobileWorkspaceDto.DemoCreateRequest request) {
        if (request == null) {
            throw new InvalidFilterException("Demo details are required.");
        }
        String source = normalizeSource(request.source());
        requireFeature(username, CP.equals(source) ? "FT0029" : "FT0030", true);
        Actor actor = loadActor(username);
        String farmerName = required(request.farmerName(), "Farmer name is required.");
        String crop = required(request.crop(), "Crop is required.");
        String brand = trimToEmpty(request.brand());
        String mobile = trimToEmpty(request.farmerMobile());
        String acres = numericText(request.acres());
        String demoDate = apiDate(request.demoDate());
        String now = now();
        String id = newId();
        String localId = UUID.randomUUID().toString();
        String json = demoJson(farmerName, mobile, crop, brand);

        if (CP.equals(source)) {
            jdbc.update("""
                    INSERT INTO dbo.Demos
                    (_id, DemoLocalId, FarmerName, FarmerMobile, MobileNumber, Crop, CropValue,
                     BrandName, SelectBrandForDemo, SelectBrandForDemoValue, DemoDetails, JsonData,
                     DateOfDemoActivity, DemoStatus, TotalAcres, Expense, IsActive,
                     CreatedBy, CreatedDate, LocalCreatedDate, UpdatedBy, UpdatedDate,
                     L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                     TenantId, TenantName)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'DemoInitiated', ?, '0.0', '1',
                            ?, ?, ?, '', '',
                            ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, localId, farmerName, mobile, mobile, crop, crop,
                    brand, brand, brand, json, json, demoDate, acres, actor.username(), now, now,
                    actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                    actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                    actor.l5Id(), actor.l5Name(), actor.tenantId(), actor.tenantName());
        } else {
            jdbc.update("""
                    INSERT INTO dbo.SeedDemos
                    (_id, SeedDemoLocalId, FarmerName, FarmerMobile, MobileNumber, Crop, CropValue,
                     BrandName, SelectBrandForDemo, SelectBrandForDemoValue, SeedDemoDetails, JsonData,
                     DateOfDemoActivity, SeedDemoStatus, TotalAcres, Expense, IsActive,
                     CreatedBy, CreatedDate, LocalCreatedDate, UpdatedBy, UpdatedDate,
                     L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                     TenantId, TenantName)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'DemoInitiated', ?, '0.0', '1',
                            ?, ?, ?, '', '',
                            ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    id, localId, farmerName, mobile, mobile, crop, crop,
                    brand, brand, brand, json, json, demoDate, acres, actor.username(), now, now,
                    actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                    actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                    actor.l5Id(), actor.l5Name(), actor.tenantId(), actor.tenantName());
        }
        return new MobileWorkspaceDto.MutationResult(id, "Demo saved successfully.");
    }

    @Transactional(readOnly = true)
    public MobileWorkspaceDto.ExpensePage expenses(String username, String tab) {
        requireFeature(username, "FT0031", false);
        Actor actor = loadActor(username);
        String normalizedTab = "pending".equalsIgnoreCase(tab) ? "pending" : "submitted";
        String sql = "pending".equals(normalizedTab)
                ? """
                  SELECT TOP 100 _id, UserName, FirstName, ExpenseType, TotalExpenseAmount,
                         ExpenseClaimedOn, ExpenseApprovalstatus, ExpenseRemarks
                  FROM dbo.Expense
                  WHERE SupervisorUserName = ? AND ExpenseApprovalstatus = '0'
                  ORDER BY ExpenseClaimedOn DESC
                  """
                : """
                  SELECT TOP 100 _id, UserName, FirstName, ExpenseType, TotalExpenseAmount,
                         ExpenseClaimedOn, ExpenseApprovalstatus, ExpenseRemarks
                  FROM dbo.Expense
                  WHERE UserName = ?
                  ORDER BY ExpenseClaimedOn DESC
                  """;
        List<MobileWorkspaceDto.ExpenseRow> rows = jdbc.query(sql,
                (rs, rowNum) -> {
                    String status = trimToEmpty(rs.getString("ExpenseApprovalstatus"));
                    return new MobileWorkspaceDto.ExpenseRow(
                            text(rs.getString("_id")),
                            text(rs.getString("UserName")),
                            text(rs.getString("FirstName")),
                            text(rs.getString("ExpenseType")),
                            text(rs.getString("TotalExpenseAmount")),
                            dateOnly(rs.getString("ExpenseClaimedOn")),
                            status,
                            expenseStatusLabel(status),
                            text(rs.getString("ExpenseRemarks")));
                }, actor.username());
        return new MobileWorkspaceDto.ExpensePage(normalizedTab, rows);
    }

    @Transactional(readOnly = true)
    public List<MobileWorkspaceDto.ExpenseTypeOption> expenseOptions(String username) {
        EffectivePermissionsDto permissions = requireFeature(username, "FT0031", false);
        Actor actor = loadActor(username);
        String tenantId = text(permissions.tenantId());
        if (tenantId == null) {
            tenantId = actor.tenantId();
        }
        if (tenantId == null) {
            throw new ForbiddenException("The account has no tenant scope.");
        }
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
                WHERE TenantId = ? AND ExpenseTypeId IS NOT NULL AND ExpenseSubTypeId IS NOT NULL
                ORDER BY ExpenseTypeId, ExpenseSubTypeId
                """, (rs, rowNum) -> new ExpenseMasterRow(
                        text(rs.getString("ExpenseTypeId")),
                        text(rs.getString("TypeName")),
                        text(rs.getString("ExpenseSubTypeId")),
                        text(rs.getString("SubTypeName"))),
                tenantId);
        Map<String, String> typeNames = new LinkedHashMap<>();
        Map<String, List<MobileWorkspaceDto.ExpenseSubTypeOption>> grouped = new LinkedHashMap<>();
        for (ExpenseMasterRow row : rows) {
            if (row.typeId() == null || row.subTypeId() == null) {
                continue;
            }
            String typeName = defaultIfBlank(row.typeName(), row.typeId());
            typeNames.putIfAbsent(row.typeId(), typeName);
            grouped.computeIfAbsent(row.typeId(), ignored -> new ArrayList<>())
                    .add(new MobileWorkspaceDto.ExpenseSubTypeOption(
                            row.subTypeId(), defaultIfBlank(row.subTypeName(), row.subTypeId())));
        }
        List<MobileWorkspaceDto.ExpenseTypeOption> result = new ArrayList<>();
        for (Map.Entry<String, List<MobileWorkspaceDto.ExpenseSubTypeOption>> entry : grouped.entrySet()) {
            result.add(new MobileWorkspaceDto.ExpenseTypeOption(
                    entry.getKey(), typeNames.get(entry.getKey()), entry.getValue()));
        }
        return result;
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult createExpense(
            String username, MobileWorkspaceDto.ExpenseCreateRequest request) {
        if (request == null) {
            throw new InvalidFilterException("Expense details are required.");
        }
        EffectivePermissionsDto permissions = requireFeature(username, "FT0031", true);
        Actor actor = loadActor(username);
        String tenantId = text(permissions.tenantId());
        if (tenantId == null) {
            tenantId = actor.tenantId();
        }
        if (tenantId == null) {
            throw new ForbiddenException("The account has no tenant scope.");
        }
        String typeId = trimToEmpty(request.expenseTypeId());
        String subTypeId = trimToEmpty(request.expenseSubTypeId());
        String type;
        String subTypeName = "";
        if (!typeId.isEmpty() || !subTypeId.isEmpty()) {
            if (typeId.isEmpty() || subTypeId.isEmpty()) {
                throw new InvalidFilterException("Expense type and sub type are required.");
            }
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
            type = defaultIfBlank(row.typeName(), typeId);
            subTypeName = defaultIfBlank(row.subTypeName(), subTypeId);
        } else {
            type = required(request.expenseType(), "Expense type is required.");
        }
        String amount = numericText(request.amount());
        if (number(amount) <= 0) {
            throw new InvalidFilterException("Expense amount must be greater than zero.");
        }
        String claimedOn = apiDate(request.expenseDate());
        LocalDate claimedDate = parseExpenseDate(request.expenseDate());
        String now = now();
        String id = newId();
        String localId = UUID.randomUUID().toString();
        LinkedActivityRow activity = null;
        String activityId = trimToEmpty(request.activityId());
        if (!activityId.isEmpty()) {
            activity = loadLinkedActivity(activityId, actor.username(), tenantId);
            List<String> existing = jdbc.query("""
                    SELECT TOP 1 _id FROM dbo.Expense
                    WHERE CreatedBy = ? AND ActivityLocalId = ?
                    ORDER BY CreatedDate DESC
                    """, (rs, rowNum) -> rs.getString("_id"),
                    actor.username(), activity.generalLocalId());
            if (!existing.isEmpty()) {
                return new MobileWorkspaceDto.MutationResult(
                        existing.get(0), "Expense already added for this activity.");
            }
        }
        String expenseList = expenseListJson(typeId, type, subTypeId, subTypeName, amount);
        String activityType = activity == null ? "" : defaultIfBlank(activity.generalActivityValue(), "");
        String activityDetails = activity == null
                ? "" : defaultIfBlank(activity.jsonData(), "{}");
        String month = String.valueOf(claimedDate.getMonthValue());
        String year = String.valueOf(claimedDate.getYear());
        String monthYear = claimedDate
                .format(DateTimeFormatter.ofPattern("MMM-yy", Locale.ENGLISH))
                .toUpperCase(Locale.ROOT);
        jdbc.update("""
                INSERT INTO dbo.Expense
                (_id, ExpenseLocalId, UserName, FirstName, ExpenseType, ExpenseTypeId,
                 ExpenseAmount, TotalExpenseAmount, ExpenseClaimedOn, ExpenseApprovalstatus,
                 ExpenseRemarks, SupervisorUserName, ExpenseList,
                 Activity, ActivityValue, GeneralActivity, GeneralActivityValue,
                 ActivityLocalId, ActivityType, ActivityDetails, DateOfGeneralActivity,
                 GeneralActivityVillage, GeneralActivityFarmersCount, GeneralActivityRemarks,
                 BrandValue, CropValue, Month, Year, MonthYear,
                 CreatedBy, CreatedDate, LocalCreatedDate, UpdatedBy, UpdatedDate,
                 L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                 TenantId, TenantName)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, '0', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        ?, ?, ?, '', '', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, localId, actor.username(), actor.firstName(), type, nullIfEmpty(typeId),
                amount, amount, claimedOn, trimToEmpty(request.remarks()), actor.supervisorId(),
                expenseList,
                activity == null ? "" : defaultIfBlank(activity.activityCode(), ""),
                activity == null ? "" : defaultIfBlank(activity.activityValue(), ""),
                activity == null ? "" : defaultIfBlank(activity.generalActivityCode(), ""),
                activityType,
                activity == null ? "" : activity.generalLocalId(),
                activityType,
                activityDetails,
                activity == null ? "" : defaultIfBlank(activity.activityDate(), ""),
                activity == null ? "" : defaultIfBlank(activity.generalActivityVillage(), ""),
                activity == null ? "" : defaultIfBlank(activity.farmersCount(), ""),
                activity == null ? "" : defaultIfBlank(activity.generalActivityRemarks(), ""),
                activity == null ? "" : defaultIfBlank(activity.brandValue(), ""),
                activity == null ? "" : defaultIfBlank(activity.cropValue(), ""),
                month, year, monthYear,
                actor.username(), now, now,
                actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                actor.l5Id(), actor.l5Name(),
                tenantId,
                defaultIfBlank(text(permissions.tenantName()), defaultIfBlank(actor.tenantName(), tenantId)));
        return new MobileWorkspaceDto.MutationResult(
                id,
                activity == null
                        ? "Expense submitted successfully."
                        : "Expense added for the activity successfully.");
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult createActivity(
            String username, MobileWorkspaceDto.ActivityCreateRequest request) {
        if (request == null) {
            throw new InvalidFilterException("Activity details are required.");
        }
        EffectivePermissionsDto permissions = requireFeature(username, "FT0028", true);
        Actor actor = loadActor(username);
        String tenantId = text(permissions.tenantId());
        if (tenantId == null) {
            tenantId = actor.tenantId();
        }
        String tenantName = text(permissions.tenantName());
        if (tenantName == null) {
            tenantName = actor.tenantName();
        }

        String categoryCode;
        String categoryName;
        String itemCode;
        String itemName;
        String requestedCategoryId = trimToEmpty(request.categoryId());
        String requestedItemId = trimToEmpty(request.itemId());
        if (!requestedCategoryId.isEmpty() || !requestedItemId.isEmpty()) {
            if (requestedCategoryId.isEmpty() || requestedItemId.isEmpty()) {
                throw new InvalidFilterException("Activity category and item are required.");
            }
            List<ActivitySelectionRow> rows = jdbc.query("""
                    SELECT c.LookupCategoryId, c.LookupCategoryName, l.ItemId,
                           COALESCE(
                               NULLIF(LTRIM(RTRIM(JSON_VALUE(l.LangData, '$.en'))), ''),
                               NULLIF(LTRIM(RTRIM(l.en)), ''),
                               l.ItemId
                           ) AS ItemName
                    FROM dbo.Lookup l
                    JOIN dbo.LookupCategory c
                      ON c.LookupCategoryId = l.LookupCategoryId
                     AND c.TenantId = l.TenantId
                    WHERE c.TenantId = ? AND c.IsActive = '1'
                      AND c.LookupCategoryName LIKE 'GO[_]%'
                      AND LOWER(c.LookupCategoryId) <> 'lcgoexpwin'
                      AND l.IsActive = '1'
                      AND LOWER(c.LookupCategoryId) = LOWER(?)
                      AND LOWER(l.ItemId) = LOWER(?)
                    """, (rs, rowNum) -> new ActivitySelectionRow(
                            text(rs.getString("LookupCategoryId")),
                            text(rs.getString("LookupCategoryName")),
                            text(rs.getString("ItemId")),
                            text(rs.getString("ItemName"))),
                    tenantId, requestedCategoryId, requestedItemId);
            if (rows.isEmpty()) {
                throw new InvalidFilterException("Selected activity is not available.");
            }
            ActivitySelectionRow selection = rows.get(0);
            categoryCode = selection.categoryCode();
            categoryName = ActivityCatalogNames.displayCategoryName(selection.categoryName());
            itemCode = selection.itemCode();
            itemName = selection.itemName();
        } else {
            String legacyType = required(request.activityType(), "Activity type is required.");
            categoryCode = legacyType;
            categoryName = legacyType;
            itemCode = legacyType;
            itemName = legacyType;
        }

        String now = now();
        String id = newId();
        String localId = UUID.randomUUID().toString();
        String farmerName = trimToEmpty(request.farmerName());
        String farmerMobile = trimToEmpty(request.farmerMobile());
        String crop = trimToEmpty(request.crop());
        String brand = trimToEmpty(request.brand());
        String remarks = trimToEmpty(request.remarks());
        String json = activityJson(
                categoryCode, categoryName, itemCode, itemName,
                farmerName, farmerMobile, crop, brand, remarks, localId, now);

        jdbc.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, GeneralActivityId, GeneralLocalId, GeneralActivity, Activity,
                 GeneralActivityValue, ActivityValue, GeneralActivityFarmerName,
                 GeneralActivityFarmerMobile, CropValue, BrandValue, GeneralActivityRemarks,
                 JsonData, DateOfGeneralActivity, Status, IsSync, Expense, ExpenseRequired,
                 FirstName, RoleId, RoleName, CreatedBy, CreatedDate, LocalCreatedDate,
                 UpdatedBy, UpdatedDate, L1Id, L1Name, L2Id, L2Name, L3Id, L3Name,
                 L4Id, L4Name, L5Id, L5Name, TenantId, TenantName)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'Completed', '0', '0.0', '0',
                        ?, ?, ?, ?, ?, ?, '', '',
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, localId, localId, itemCode, categoryCode,
                itemName, categoryName, farmerName,
                farmerMobile, crop, brand, remarks,
                json, now, actor.firstName(), actor.roleId(), actor.roleName(),
                actor.username(), now, now,
                actor.l1Id(), actor.l1Name(), actor.l2Id(), actor.l2Name(),
                actor.l3Id(), actor.l3Name(), actor.l4Id(), actor.l4Name(),
                actor.l5Id(), actor.l5Name(), tenantId, tenantName);
        return new MobileWorkspaceDto.MutationResult(id, "Activity saved successfully.");
    }

    @Transactional
    public MobileWorkspaceDto.MutationResult createLeave(
            String username, MobileWorkspaceDto.LeaveCreateRequest request) {
        if (request == null) {
            throw new InvalidFilterException("Leave details are required.");
        }
        requireFeature(username, "FT0032", true);
        Actor actor = loadActor(username);
        LocalDate fromDay = parseApiDate(required(request.fromDate(), "Leave start date is required."));
        LocalDate toDay = parseApiDate(required(request.toDate(), "Leave end date is required."));
        if (toDay.isBefore(fromDay)) {
            throw new InvalidFilterException("Leave end date must be on or after the start date.");
        }
        String from = fromDay.format(LEGACY_DATE);
        String to = toDay.format(LEGACY_DATE);
        String now = now();
        String id = newId();
        jdbc.update("""
                INSERT INTO dbo.Leaves
                (_id, UserName, UserFirstName, LeavePurpose, FromDate, ToDate, LeaveStatus,
                 Remarks, CreatedBy, CreatedDate, UpdatedBy, UpdatedDate,
                 RoleId, RoleName, L1Id, L1Name, L2Id, L2Name, L3Id, L3Name,
                 L4Id, L4Name, L5Id, L5Name, TenantId, TenantName)
                VALUES (?, ?, ?, ?, ?, ?, '0', ?, ?, ?, '', '',
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, actor.username(), actor.firstName(),
                defaultIfBlank(request.purpose(), "Casual Leave"), from, to,
                trimToEmpty(request.remarks()), actor.username(), now,
                actor.roleId(), actor.roleName(), actor.l1Id(), actor.l1Name(),
                actor.l2Id(), actor.l2Name(), actor.l3Id(), actor.l3Name(),
                actor.l4Id(), actor.l4Name(), actor.l5Id(), actor.l5Name(),
                actor.tenantId(), actor.tenantName());
        return new MobileWorkspaceDto.MutationResult(id, "Leave request submitted successfully.");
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

    private String expenseListJson(
            String typeId, String typeName,
            String subTypeId, String subTypeName, String amount) {
        ObjectNode item = objectMapper.createObjectNode();
        if (!typeId.isEmpty()) {
            item.put("ExpenseTypeId", typeId);
        }
        item.putObject("ExpenseType").put("en", typeName);
        if (!subTypeId.isEmpty()) {
            item.put("ExpenseSubTypeId", subTypeId);
            item.putObject("ExpenseSubType").put("en", subTypeName);
        }
        item.put("ExpenseAmount", number(amount));
        item.putNull("ExpenseProof1");
        item.putNull("ExpenseProof2");
        ArrayNode list = objectMapper.createArrayNode();
        list.add(item);
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Expense payload could not be encoded.", ex);
        }
    }

    private static LocalDate parseExpenseDate(String value) {
        try {
            return LocalDate.parse(trimToEmpty(value), API_DATE);
        } catch (DateTimeParseException ex) {
            return LocalDate.now();
        }
    }

    private static String nullIfEmpty(String value) {
        String normalized = trimToEmpty(value);
        return normalized.isEmpty() ? null : normalized;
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

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private static String normalizeSource(String source) {
        String value = trimToEmpty(source).toUpperCase(Locale.ROOT);
        if (!CP.equals(value) && !SEED.equals(value)) {
            throw new InvalidFilterException("Demo source must be CP or SEED.");
        }
        return value;
    }

    private static String required(String value, String message) {
        String normalized = trimToEmpty(value);
        if (normalized.isEmpty()) {
            throw new InvalidFilterException(message);
        }
        return normalized;
    }

    private static String apiDate(String value) {
        String normalized = trimToEmpty(value);
        if (normalized.isEmpty()) {
            return LocalDate.now().format(API_DATE) + "T00:00:00.000+0000";
        }
        try {
            return LocalDate.parse(normalized, API_DATE).format(API_DATE) + "T00:00:00.000+0000";
        } catch (DateTimeParseException ex) {
            throw new InvalidFilterException("Date must use yyyy-MM-dd.");
        }
    }

    private static LocalDate parseApiDate(String value) {
        try {
            return LocalDate.parse(value, API_DATE);
        } catch (DateTimeParseException ex) {
            throw new InvalidFilterException("Date must use yyyy-MM-dd.");
        }
    }

    private static String dateOnly(String value) {
        String normalized = trimToEmpty(value);
        return normalized.length() >= 10 ? normalized.substring(0, 10) : normalized;
    }

    private static String expenseStatusLabel(String status) {
        return switch (status) {
            case "0" -> "Pending";
            case "1" -> "Approved";
            case "2" -> "Rejected";
            default -> status.isEmpty() ? "Unknown" : status;
        };
    }

    private static String numericText(String value) {
        String normalized = trimToEmpty(value).replace(',', '.');
        if (normalized.isEmpty()) {
            return "0.0";
        }
        try {
            return Double.toString(Double.parseDouble(normalized));
        } catch (NumberFormatException ex) {
            throw new InvalidFilterException("Value must be a number.");
        }
    }

    private static double number(String value) {
        try {
            return Double.parseDouble(trimToEmpty(value));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String demoJson(String farmerName, String mobile, String crop, String brand) {
        return "{\"FarmerName\":\"" + escape(farmerName) + "\",\"FarmerMobile\":\""
                + escape(mobile) + "\",\"CropValue\":[\"" + escape(crop) + "\"],\"BrandValue\":[\""
                + escape(brand) + "\"]}";
    }

    private static String escape(String value) {
        return trimToEmpty(value).replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String defaultIfBlank(String value, String fallback) {
        String normalized = trimToEmpty(value);
        return normalized.isEmpty() ? fallback : normalized;
    }

    private static String activityJson(
            String categoryCode,
            String categoryName,
            String itemCode,
            String itemName,
            String farmerName,
            String farmerMobile,
            String crop,
            String brand,
            String remarks,
            String localId,
            String createdDate) {
        return "{\"Activity\":\"" + escape(categoryCode)
                + "\",\"ActivityValue\":\"" + escape(categoryName)
                + "\",\"GeneralActivity\":\"" + escape(itemCode)
                + "\",\"GeneralActivityValue\":\"" + escape(itemName)
                + "\",\"GeneralActivityFarmerName\":\"" + escape(farmerName)
                + "\",\"GeneralActivityFarmerMobile\":\"" + escape(farmerMobile)
                + "\",\"CropValue\":[\"" + escape(crop)
                + "\"],\"BrandValue\":[\"" + escape(brand)
                + "\"],\"GeneralActivityRemarks\":\"" + escape(remarks)
                + "\",\"GeneralLocalId\":\"" + escape(localId)
                + "\",\"LocalCreatedDate\":\"" + escape(createdDate) + "\"}";
    }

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

    private record ActivitySelectionRow(
            String categoryCode,
            String categoryName,
            String itemCode,
            String itemName) {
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

    private record LinkedActivityRow(
            String id, String generalLocalId, String activityCode, String activityValue,
            String generalActivityCode, String generalActivityValue, String activityDate,
            String brandValue, String cropValue, String generalActivityVillage,
            String farmersCount, String generalActivityRemarks, String jsonData) {
    }
}