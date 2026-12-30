package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.ExpenseWindowDto;
import com.attendance.management.dto.MobileExpenseDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@JdbcTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:mobile-expense;DB_CLOSE_DELAY=-1;MODE=MSSQLServer;NON_KEYWORDS=YEAR,MONTH,DATE,ROLE,VALUE,KEY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:expense-test-schema.sql",
        "app.expense-proof.upload-dir=target/test-expense-proofs"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        MobileExpenseService.class,
        ExpenseWindowSettingsService.class,
        ExpenseProofStorageService.class,
        MobileExpenseServiceTest.JsonConfig.class
})
class MobileExpenseServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final Path UPLOAD_DIR =
            Paths.get("target/test-expense-proofs").toAbsolutePath().normalize();

    @org.springframework.boot.test.context.TestConfiguration
    static class JsonConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MobileExpenseService service;

    @Autowired
    private ExpenseWindowSettingsService windowSettings;

    @MockitoBean
    private RbacService rbacService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seed() throws IOException {
        cleanUploadDir();
        for (String table : List.of(
                "Expense", "ExpenseMaster", "GeneralActivities", "Lookup", "LookupCategory",
                "UserDetails", "Role", "Module", "Tenants")) {
            jdbc.update("DELETE FROM dbo." + table);
        }
        user("I00827", "Asha", "Rao", "I00775");
        user("I00775", "Vikram", "Sen", null);
        user("I00999", "Other", "User", null);
        user("admin", "Admin", "User", null);

        expenseMaster("LKP0399", "EX1", "Local Conveyance/Logistics", "Bus");
        expenseMaster("LKP0400", "EX2", "Stationery", "Pens");
    }

    @AfterEach
    void cleanup() throws IOException {
        cleanUploadDir();
    }

    @Test
    void detailParsesItemsProofsActivityHistoryAndOwnerFlags() {
        givenPermission("i00827", false);
        LocalDate today = LocalDate.now(ZONE);
        String expenseList = """
                [
                  {"ExpenseTypeId":"LKP0399","ExpenseType":{"en":"Local Conveyance/Logistics"},"ExpenseSubTypeId":"EX1","ExpenseSubType":{"en":"Bus"},"ExpenseAmount":100.0,"ExpenseProof1":"https://legacy.example/p1.jpg","ExpenseProof2":null},
                  {"ExpenseTypeId":"LKP0400","ExpenseType":{"en":"Stationery"},"ExpenseSubTypeId":"EX2","ExpenseSubType":{"en":"Pens"},"ExpenseAmount":200.0,"ExpenseProof1":"/api/mobile/workspace/expenses/proofs/a.jpg","ExpenseProof2":""}
                ]
                """;
        insertPendingExpense("E1", "I00827", "I00775", today.toString(),
                "Local Conveyance/Logistics", expenseList, "300.0");
        jdbc.update("""
                UPDATE dbo.Expense
                SET ExpenseProof1 = 'https://legacy.example/p1.jpg',
                    ExpenseProof2 = '',
                    TotalBillProof1 = 'https://legacy.example/p1.jpg',
                    TotalBillProof2 = '/api/mobile/workspace/expenses/proofs/b.jpg',
                    TotalBillProof3 = NULL,
                    ApprovalHistory = ?,
                    ApprovalRemarks = NULL,
                    ActivityLocalId = 'loc-1',
                    ActivityType = 'Seed Demo',
                    ActivityDetails = ?,
                    DateOfGeneralActivity = '2025-11-29T00:00:00.000+0000',
                    GeneralActivityVillage = 'Village One',
                    GeneralActivityFarmersCount = '12',
                    GeneralActivityRemarks = '',
                    TotalAcres = '2',
                    CropValue = '["MAIZE"]',
                    BrandValue = '["BrandA","BrandB"]'
                WHERE _id = 'E1'
                """,
                "[{\"ExpenseApprovalstatus\":0,\"TotalExpenseAmount\":300.0,\"ApprovalRemarks\":\"Submitted\",\"ApprovedBy\":\"\",\"ApprovedDate\":\"2026-12-29T10:00:00.000+0000\"}]",
                "{\"GeneralActivityValue\":\"Seed Demo\",\"CropValue\":[\"MAIZE\"],\"BrandValue\":[\"BrandA\",\"BrandB\"],\"L5Value\":\"Village One\",\"TotalAcres\":\"2\",\"DateOfGeneralActivity\":\"2025-11-29\",\"GeneralActivityRemarks\":\"Field demo\"}");

        MobileExpenseDto.Detail detail = service.detail("i00827", "E1");

        assertThat(detail.id()).isEqualTo("E1");
        assertThat(detail.userName()).isEqualTo("I00827");
        assertThat(detail.employeeName()).isEqualTo("Asha Rao");
        assertThat(detail.expenseType()).isEqualTo("Local Conveyance/Logistics +1");
        assertThat(detail.amount()).isEqualTo("300.0");
        assertThat(detail.claimedOn()).isEqualTo(today.toString());
        assertThat(detail.status()).isEqualTo("0");
        assertThat(detail.statusLabel()).isEqualTo("Pending");
        assertThat(detail.remarks()).isEqualTo("Legacy remarks");
        assertThat(detail.supervisorUserName()).isEqualTo("I00775");
        assertThat(detail.items()).hasSize(2);
        assertThat(detail.items().get(0).expenseTypeId()).isEqualTo("LKP0399");
        assertThat(detail.items().get(0).expenseType()).isEqualTo("Local Conveyance/Logistics");
        assertThat(detail.items().get(0).expenseSubTypeId()).isEqualTo("EX1");
        assertThat(detail.items().get(0).expenseSubType()).isEqualTo("Bus");
        assertThat(detail.items().get(0).amount()).isEqualTo(100.0);
        assertThat(detail.items().get(0).proofs())
                .containsExactly("https://legacy.example/p1.jpg");
        assertThat(detail.items().get(1).amount()).isEqualTo(200.0);
        assertThat(detail.proofs()).containsExactly(
                "https://legacy.example/p1.jpg",
                "/api/mobile/workspace/expenses/proofs/a.jpg",
                "/api/mobile/workspace/expenses/proofs/b.jpg");
        assertThat(detail.approvalHistory()).hasSize(1);
        assertThat(detail.approvalHistory().get(0).status()).isEqualTo("0");
        assertThat(detail.approvalHistory().get(0).statusLabel()).isEqualTo("Pending");
        assertThat(detail.approvalHistory().get(0).remarks()).isEqualTo("Submitted");
        assertThat(detail.approvalHistory().get(0).approvedDate())
                .isEqualTo("2026-12-29T10:00:00.000+0000");
        assertThat(detail.approvalRemarks()).isNull();
        assertThat(detail.activity()).isNotNull();
        assertThat(detail.activity().activityLocalId()).isEqualTo("loc-1");
        assertThat(detail.activity().activityType()).isEqualTo("Seed Demo");
        assertThat(detail.activity().activityName()).isEqualTo("Seed Demo");
        assertThat(detail.activity().crop()).isEqualTo("MAIZE");
        assertThat(detail.activity().brand()).isEqualTo("BrandA, BrandB");
        assertThat(detail.activity().date()).isEqualTo("2025-11-29");
        assertThat(detail.activity().village()).isEqualTo("Village One");
        assertThat(detail.activity().acres()).isEqualTo("2");
        assertThat(detail.activity().farmersCount()).isEqualTo("12");
        assertThat(detail.activity().remarks()).isEqualTo("Field demo");
        assertThat(detail.canApprove()).isFalse();
        assertThat(detail.canEdit()).isTrue();
        assertThat(detail.editWindowEndsOn()).isEqualTo(today.plusDays(7).toString());
    }

    @Test
    void detailGrantsApproveOnlyToAssignedSupervisorWithWriteAndPendingStatus() {
        LocalDate today = LocalDate.now(ZONE);
        insertPendingExpense("E2", "I00827", "I00775", today.toString(),
                "Travel", "[]", "100.0");

        givenPermission("i00827", false);
        assertThat(service.detail("i00827", "E2").canApprove()).isFalse();

        givenPermission("i00775", false);
        MobileExpenseDto.Detail supervisorDetail = service.detail("i00775", "E2");
        assertThat(supervisorDetail.canApprove()).isTrue();
        assertThat(supervisorDetail.canEdit()).isFalse();
        assertThat(supervisorDetail.editWindowEndsOn()).isNull();

        givenPermission("i00775", true);
        assertThat(service.detail("i00775", "E2").canApprove()).isFalse();

        givenPermission("i00999", false);
        assertThatThrownBy(() -> service.detail("i00999", "E2"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("do not have access");

        jdbc.update("UPDATE dbo.Expense SET ExpenseApprovalstatus = '1' WHERE _id = 'E2'");
        givenPermission("i00775", false);
        assertThat(service.detail("i00775", "E2").canApprove()).isFalse();
        assertThat(service.detail("i00775", "E2").statusLabel()).isEqualTo("Approved");
    }

    @Test
    void detailFallsBackToLegacyColumnsAndReportsExpiredEditWindow() {
        givenPermission("i00827", false);
        LocalDate old = LocalDate.now(ZONE).minusDays(10);
        jdbc.update("""
                INSERT INTO dbo.Expense
                (_id, UserName, FirstName, ExpenseType, ExpenseTypeId, ExpenseAmount,
                 TotalExpenseAmount, CorrectedTotalExpenseAmount, ExpenseClaimedOn,
                 ExpenseApprovalstatus, SupervisorUserName, ExpenseList, CreatedBy, TenantId)
                VALUES ('E3', 'I00827', 'Asha Rao', 'Travel', 'LKP0399', '300.0', '350.0',
                        '375.0', ?, '0', 'I00775', 'not-json', 'I00827', 'TE000001')
                """, old.toString());

        MobileExpenseDto.Detail detail = service.detail("i00827", "E3");

        assertThat(detail.items()).hasSize(1);
        assertThat(detail.items().get(0).expenseTypeId()).isEqualTo("LKP0399");
        assertThat(detail.items().get(0).expenseType()).isEqualTo("Travel");
        assertThat(detail.items().get(0).amount()).isEqualTo(375.0);
        assertThat(detail.amount()).isEqualTo("375.0");
        assertThat(detail.expenseType()).isEqualTo("Travel");
        assertThat(detail.activity()).isNull();
        assertThat(detail.claimedOn()).isEqualTo(old.toString());
        assertThat(detail.canEdit()).isFalse();
        assertThat(detail.editWindowEndsOn()).isEqualTo(old.plusDays(7).toString());
        assertThat(detail.approvalHistory()).isEmpty();
        assertThat(detail.proofs()).isEmpty();

        assertThatThrownBy(() -> service.detail("i00827", "MISSING"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Expense not found.");
    }

    @Test
    void approveAppendsHistoryAndUpdatesStatus() throws Exception {
        givenPermission("i00775", false);
        LocalDate today = LocalDate.now(ZONE);
        insertPendingExpense("E4", "I00827", "I00775", today.toString(), "Travel",
                "[{\"ExpenseAmount\":100.0},{\"ExpenseAmount\":200.0}]", "300.0");
        jdbc.update("UPDATE dbo.Expense SET ApprovalHistory = ? WHERE _id = 'E4'",
                "[{\"ExpenseApprovalstatus\":0,\"TotalExpenseAmount\":300.0,\"ApprovalRemarks\":\"Submitted\",\"ApprovedBy\":\"\",\"ApprovedDate\":\"2026-12-29T10:00:00.000+0000\"}]");

        MobileWorkspaceDto.MutationResult result =
                service.approve("i00775", "E4", "  Looks good  ");

        assertThat(result.id()).isEqualTo("E4");
        assertThat(result.message()).isEqualTo("Expense approved successfully.");
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT ExpenseApprovalstatus, ApprovedBy, ApprovedDate, ApprovalRemarks,
                       ApprovalHistory, UpdatedBy, UpdatedDate
                FROM dbo.Expense WHERE _id = 'E4'
                """);
        assertThat(row.get("ExpenseApprovalstatus")).isEqualTo("1");
        assertThat(row.get("ApprovedBy")).isEqualTo("Vikram Sen");
        assertThat((String) row.get("ApprovedDate"))
                .matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\+0000");
        assertThat(row.get("ApprovalRemarks")).isEqualTo("Looks good");
        assertThat(row.get("UpdatedBy")).isEqualTo("I00775");
        assertThat(row.get("UpdatedDate")).isNotNull();

        JsonNode history = objectMapper.readTree((String) row.get("ApprovalHistory"));
        assertThat(history.isArray()).isTrue();
        assertThat(history).hasSize(2);
        assertThat(history.get(0).path("ApprovalRemarks").asText()).isEqualTo("Submitted");
        assertThat(history.get(0).path("ExpenseApprovalstatus").asInt()).isZero();
        JsonNode appended = history.get(1);
        assertThat(appended.path("ExpenseApprovalstatus").asInt()).isEqualTo(1);
        assertThat(appended.path("TotalExpenseAmount").asDouble()).isEqualTo(300.0);
        assertThat(appended.path("ApprovalRemarks").asText()).isEqualTo("Looks good");
        assertThat(appended.path("ApprovedBy").asText()).isEqualTo("Vikram Sen");
        assertThat(appended.path("ApprovedDate").asText()).isEqualTo(row.get("ApprovedDate"));
    }

    @Test
    void rejectStartsNewHistoryWhenExistingJsonIsInvalid() throws Exception {
        givenPermission("i00775", false);
        LocalDate today = LocalDate.now(ZONE);
        insertPendingExpense("E5", "I00827", "I00775", today.toString(), "Travel", "[]", "250.0");
        jdbc.update("UPDATE dbo.Expense SET ApprovalHistory = 'not-json' WHERE _id = 'E5'");

        MobileWorkspaceDto.MutationResult result = service.reject("i00775", "E5", "");

        assertThat(result.id()).isEqualTo("E5");
        assertThat(result.message()).isEqualTo("Expense rejected successfully.");
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT ExpenseApprovalstatus, ApprovedBy, ApprovalRemarks, ApprovalHistory
                FROM dbo.Expense WHERE _id = 'E5'
                """);
        assertThat(row.get("ExpenseApprovalstatus")).isEqualTo("2");
        assertThat(row.get("ApprovedBy")).isEqualTo("Vikram Sen");
        assertThat(row.get("ApprovalRemarks")).isEqualTo("");
        JsonNode history = objectMapper.readTree((String) row.get("ApprovalHistory"));
        assertThat(history).hasSize(1);
        assertThat(history.get(0).path("ExpenseApprovalstatus").asInt()).isEqualTo(2);
        assertThat(history.get(0).path("TotalExpenseAmount").asDouble()).isEqualTo(250.0);
        assertThat(history.get(0).path("ApprovalRemarks").asText()).isEmpty();
    }

    @Test
    void reviewRequiresAssignedSupervisorPendingStatusWriteGrantAndRemarksLimit() {
        LocalDate today = LocalDate.now(ZONE);
        insertPendingExpense("E6", "I00827", "I00775", today.toString(), "Travel", "[]", "100.0");

        givenPermission("i00827", false);
        assertThatThrownBy(() -> service.approve("i00827", "E6", "ok"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Only the assigned supervisor can review this claim.");

        givenPermission("i00775", true);
        assertThatThrownBy(() -> service.reject("i00775", "E6", "no"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("read-only");

        givenPermission("i00775", false);
        assertThatThrownBy(() -> service.approve("i00775", "E6", "x".repeat(501)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Remarks cannot exceed 500 characters.");

        jdbc.update("UPDATE dbo.Expense SET ExpenseApprovalstatus = '2' WHERE _id = 'E6'");
        assertThatThrownBy(() -> service.approve("i00775", "E6", "ok"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Only pending claims can be approved.");
        assertThatThrownBy(() -> service.reject("i00775", "E6", "no"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Only pending claims can be rejected.");
    }

    @Test
    void createSubmitStoresMultiItemExpenseWithBillPhoto() throws Exception {
        givenPermission("i00827", false);
        LocalDate today = LocalDate.now(ZONE);
        String items = """
                [{"expenseTypeId":"LKP0399","expenseSubTypeId":"EX1","amount":"100.50"},
                 {"expenseTypeId":"LKP0400","expenseSubTypeId":"EX2","amount":"199.50"}]
                """;
        MultipartFile photo = new MockMultipartFile(
                "billPhotos", "receipt.JPG", "image/jpeg", new byte[]{1, 2, 3});

        MobileWorkspaceDto.MutationResult result = service.submit(
                "i00827", null, items, today.toString(), "  Team travel ", null, null,
                new MultipartFile[]{photo});

        assertThat(result.id()).isNotBlank();
        assertThat(result.message()).isEqualTo("Expense submitted successfully.");
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT * FROM dbo.Expense WHERE _id = ?", result.id());
        assertThat(row.get("UserName")).isEqualTo("I00827");
        assertThat(row.get("CreatedBy")).isEqualTo("I00827");
        assertThat(row.get("FirstName")).isEqualTo("Asha");
        assertThat(row.get("SupervisorUserName")).isEqualTo("I00775");
        assertThat(row.get("ExpenseType")).isEqualTo("Local Conveyance/Logistics");
        assertThat(row.get("ExpenseTypeId")).isEqualTo("LKP0399");
        assertThat(row.get("ExpenseAmount")).isEqualTo("300.0");
        assertThat(row.get("TotalExpenseAmount")).isEqualTo("300.0");
        assertThat(row.get("ExpenseClaimedOn")).isEqualTo(today + "T00:00:00.000+0000");
        assertThat(row.get("ExpenseApprovalstatus")).isEqualTo("0");
        assertThat(row.get("ExpenseRemarks")).isEqualTo("Team travel");
        assertThat(row.get("TenantId")).isEqualTo("TE000001");
        assertThat(row.get("TenantName")).isEqualTo("TENANT ONE");
        assertThat(row.get("Month")).isEqualTo(String.valueOf(today.getMonthValue()));
        assertThat(row.get("Year")).isEqualTo(String.valueOf(today.getYear()));
        assertThat(row.get("UpdatedBy")).isEqualTo("");
        String proof1 = (String) row.get("TotalBillProof1");
        assertThat(proof1)
                .startsWith("/api/mobile/workspace/expenses/proofs/")
                .endsWith(".jpg");
        assertThat(row.get("TotalBillProof2")).isNull();
        assertThat(row.get("TotalBillProof3")).isNull();

        JsonNode list = objectMapper.readTree((String) row.get("ExpenseList"));
        assertThat(list).hasSize(2);
        assertThat(list.get(0).path("ExpenseTypeId").asText()).isEqualTo("LKP0399");
        assertThat(list.get(0).path("ExpenseType").path("en").asText())
                .isEqualTo("Local Conveyance/Logistics");
        assertThat(list.get(0).path("ExpenseSubTypeId").asText()).isEqualTo("EX1");
        assertThat(list.get(0).path("ExpenseSubType").path("en").asText()).isEqualTo("Bus");
        assertThat(list.get(0).path("ExpenseAmount").asDouble()).isEqualTo(100.5);
        assertThat(list.get(0).get("ExpenseProof1").isNull()).isTrue();
        assertThat(list.get(0).get("ExpenseProof2").isNull()).isTrue();
        assertThat(list.get(1).path("ExpenseSubType").path("en").asText()).isEqualTo("Pens");

        String storedName = proof1.substring("/api/mobile/workspace/expenses/proofs/".length());
        assertThat(Files.exists(UPLOAD_DIR.resolve(storedName))).isTrue();
        Resource resource = service.proof("i00827", storedName);
        assertThat(resource.exists()).isTrue();
        assertThat(resource.contentLength()).isEqualTo(3);
        assertThatThrownBy(() -> service.proof("i00827", "../secret.txt"))
                .isInstanceOf(ResourceNotFoundException.class);

        MobileExpenseDto.Detail detail = service.detail("i00827", result.id());
        assertThat(detail.items()).hasSize(2);
        assertThat(detail.amount()).isEqualTo("300.0");
        assertThat(detail.proofs()).containsExactly(proof1);
        assertThat(detail.expenseType()).isEqualTo("Local Conveyance/Logistics +1");
    }

    @Test
    void createSubmitEnforcesBillPhotoThresholdAndMaximumProofs() {
        givenPermission("i00827", false);
        LocalDate today = LocalDate.now(ZONE);
        String items500 =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"500.00\"}]";
        assertThatThrownBy(() -> service.submit(
                "i00827", null, items500, today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("A bill photo is required for expenses of 500 or more.");
        assertThat(countExpenses()).isZero();

        String items499 =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"499.99\"}]";
        MobileWorkspaceDto.MutationResult ok = service.submit(
                "i00827", null, items499, today.toString(), "", null, null, null);
        assertThat(ok.message()).isEqualTo("Expense submitted successfully.");

        MultipartFile[] four = new MultipartFile[]{
                new MockMultipartFile("billPhotos", "1.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("billPhotos", "2.png", "image/png", new byte[]{2}),
                new MockMultipartFile("billPhotos", "3.webp", "image/webp", new byte[]{3}),
                new MockMultipartFile("billPhotos", "4.jpg", "image/jpeg", new byte[]{4})
        };
        assertThatThrownBy(() -> service.submit(
                "i00827", null, items500, today.toString(), "", null, null, four))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("A maximum of 3 bill photos is allowed.");

        MobileWorkspaceDto.MutationResult withBill = service.submit(
                "i00827", null, items500, today.toString(), "", null, null,
                new MultipartFile[]{four[0]});
        assertThat(withBill.message()).isEqualTo("Expense submitted successfully.");

        MultipartFile bad = new MockMultipartFile(
                "billPhotos", "x.pdf", "application/pdf", new byte[]{1});
        long before = countExpenses();
        assertThatThrownBy(() -> service.submit(
                "i00827", null, items499, today.toString(), "", null, null,
                new MultipartFile[]{bad}))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("JPEG, PNG or WEBP");
        assertThat(countExpenses()).isEqualTo(before);
    }

    @Test
    void submitValidatesItemsAmountsDateAndAddWindow() {
        givenPermission("i00827", false);
        LocalDate today = LocalDate.now(ZONE);
        String one =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"10.00\"}]";

        assertThatThrownBy(() -> service.submit(
                "i00827", null, "[]", today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("At least one");
        assertThatThrownBy(() -> service.submit(
                "i00827", null, "not-json", today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("JSON array");
        assertThatThrownBy(() -> service.submit(
                "i00827", null, one, today.plusDays(1).toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Expense date cannot be in the future.");
        assertThatThrownBy(() -> service.submit(
                "i00827", null, one, today.minusDays(8).toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Expense date is outside the allowed add window (7 days).");
        assertThatThrownBy(() -> service.submit(
                "i00827", null, one, "30-12-2026", "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Expense date must use yyyy-MM-dd.");
        assertThatThrownBy(() -> service.submit(
                "i00827", null, one, today.toString(), "x".repeat(501), null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Remarks cannot exceed 500 characters.");

        String threeDecimals =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"10.123\"}]";
        assertThatThrownBy(() -> service.submit(
                "i00827", null, threeDecimals, today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("2 decimals");
        String zero =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"0\"}]";
        assertThatThrownBy(() -> service.submit(
                "i00827", null, zero, today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("greater than zero");
        String unknown =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"NOPE\",\"amount\":\"10\"}]";
        assertThatThrownBy(() -> service.submit(
                "i00827", null, unknown, today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Selected expense category is not available.");

        StringBuilder many = new StringBuilder("[");
        for (int i = 0; i < 11; i++) {
            if (i > 0) {
                many.append(',');
            }
            many.append("{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"1\"}");
        }
        many.append(']');
        assertThatThrownBy(() -> service.submit(
                "i00827", null, many.toString(), today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("A maximum of 10 expense items is allowed.");
        assertThat(countExpenses()).isZero();
    }

    @Test
    void configuredWindowChangesSettingsAndAllowedAddDates() {
        givenPermission("i00827", false);
        LocalDate today = LocalDate.now(ZONE);

        MobileExpenseDto.Settings defaults = service.settings("i00827");
        assertThat(defaults).isEqualTo(new MobileExpenseDto.Settings(7, 7, 3, 500));

        windowSettings.update("admin", new ExpenseWindowDto.UpdateRequest(10, 4));

        MobileExpenseDto.Settings configured = service.settings("i00827");
        assertThat(configured.addWindowDays()).isEqualTo(10);
        assertThat(configured.editWindowDays()).isEqualTo(4);
        assertThat(configured.maxBillPhotos()).isEqualTo(3);
        assertThat(configured.billRequiredFrom()).isEqualTo(500);

        String one =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"10.00\"}]";
        MobileWorkspaceDto.MutationResult result = service.submit(
                "i00827", null, one, today.minusDays(9).toString(), "", null, null, null);
        assertThat(result.message()).isEqualTo("Expense submitted successfully.");
        assertThatThrownBy(() -> service.submit(
                "i00827", null, one, today.minusDays(11).toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Expense date is outside the allowed add window (10 days).");
    }

    @Test
    void createSubmitLinksCompletedActivityOnce() {
        givenPermission("i00827", false);
        LocalDate today = LocalDate.now(ZONE);
        jdbc.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, GeneralLocalId, Activity, ActivityValue, GeneralActivity,
                 GeneralActivityValue, DateOfGeneralActivity, BrandValue, CropValue,
                 GeneralActivityVillage, GeneralActivityFarmersCount, GeneralActivityRemarks,
                 JsonData, CreatedBy, TenantId, Status)
                VALUES ('A1', 'loc-1', 'LC0043', 'Farmer Engagement', 'LKP0527', 'Seed Demo',
                        '2026-12-01', '["BrandA"]', '["MAIZE"]', 'Village One', '12', 'Good demo',
                        ?, 'I00827', 'TE000001', 'Completed')
                """,
                "{\"GeneralActivityValue\":\"Seed Demo\",\"CropValue\":[\"MAIZE\"],\"BrandValue\":[\"BrandA\"],\"L5Value\":\"Village One\",\"TotalAcres\":\"2\",\"GeneralActivityFarmersCount\":\"12\",\"GeneralActivityRemarks\":\"Good demo\",\"DateOfGeneralActivity\":\"2026-12-01\"}");
        String items =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"250\"}]";

        MobileWorkspaceDto.MutationResult first = service.submit(
                "i00827", null, items, today.toString(), "", "A1", null, null);

        assertThat(first.message()).isEqualTo("Expense added for the activity successfully.");
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT * FROM dbo.Expense WHERE _id = ?", first.id());
        assertThat(row.get("ActivityLocalId")).isEqualTo("loc-1");
        assertThat(row.get("ActivityType")).isEqualTo("Seed Demo");
        assertThat(row.get("Activity")).isEqualTo("LC0043");
        assertThat(row.get("ActivityValue")).isEqualTo("Farmer Engagement");
        assertThat(row.get("GeneralActivity")).isEqualTo("LKP0527");
        assertThat(row.get("GeneralActivityValue")).isEqualTo("Seed Demo");
        assertThat((String) row.get("ActivityDetails")).contains("Seed Demo");
        assertThat(row.get("BrandValue")).isEqualTo("[\"BrandA\"]");
        assertThat(row.get("CropValue")).isEqualTo("[\"MAIZE\"]");
        assertThat(row.get("DateOfGeneralActivity")).isEqualTo("2026-12-01");

        MobileWorkspaceDto.MutationResult duplicate = service.submit(
                "i00827", null, items, today.toString(), "", "A1", null, null);
        assertThat(duplicate.id()).isEqualTo(first.id());
        assertThat(duplicate.message()).isEqualTo("Expense already added for this activity.");
        assertThat(countExpenses()).isEqualTo(1);

        givenPermission("i00999", false);
        assertThatThrownBy(() -> service.submit(
                "i00999", null, items, today.toString(), "", "A1", null, null))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Activity is not available for this account.");
    }

    @Test
    void editSubmitUpdatesClaimAndProofsWithoutTouchingApprovalFields() throws Exception {
        givenPermission("i00827", false);
        LocalDate today = LocalDate.now(ZONE);
        String firstItems =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"100.00\"}]";
        MultipartFile oldFile = new MockMultipartFile(
                "billPhotos", "old.jpg", "image/jpeg", new byte[]{1});
        MobileWorkspaceDto.MutationResult created = service.submit(
                "i00827", null, firstItems, today.toString(), "First", null, null,
                new MultipartFile[]{oldFile});
        String oldProof = jdbc.queryForObject(
                "SELECT TotalBillProof1 FROM dbo.Expense WHERE _id = ?", String.class, created.id());
        jdbc.update("""
                UPDATE dbo.Expense
                SET ApprovalHistory = ?, ApprovalRemarks = 'keep', ApprovedBy = 'Prev',
                    ApprovedDate = '2026-01-01T00:00:00.000+0000'
                WHERE _id = ?
                """, "[{\"ExpenseApprovalstatus\":1,\"ApprovedBy\":\"Prev\"}]", created.id());

        String newItems = """
                [{"expenseTypeId":"LKP0400","expenseSubTypeId":"EX2","amount":"600.00"},
                 {"expenseTypeId":"LKP0399","expenseSubTypeId":"EX1","amount":"25.50"}]
                """;
        MultipartFile newFile = new MockMultipartFile(
                "billPhotos", "new.png", "image/png", new byte[]{2, 3});
        String keep = "[\"" + oldProof + "\"]";
        MobileWorkspaceDto.MutationResult updated = service.submit(
                "i00827", created.id(), newItems, today.minusDays(1).toString(), "Updated",
                null, keep, new MultipartFile[]{newFile});

        assertThat(updated.id()).isEqualTo(created.id());
        assertThat(updated.message()).isEqualTo("Expense updated successfully.");
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT * FROM dbo.Expense WHERE _id = ?", created.id());
        assertThat(row.get("ExpenseAmount")).isEqualTo("625.5");
        assertThat(row.get("TotalExpenseAmount")).isEqualTo("625.5");
        assertThat(row.get("ExpenseType")).isEqualTo("Stationery");
        assertThat(row.get("ExpenseTypeId")).isEqualTo("LKP0400");
        assertThat(row.get("ExpenseClaimedOn"))
                .isEqualTo(today.minusDays(1) + "T00:00:00.000+0000");
        assertThat(row.get("ExpenseRemarks")).isEqualTo("Updated");
        assertThat(row.get("TotalBillProof1")).isEqualTo(oldProof);
        String newProof = (String) row.get("TotalBillProof2");
        assertThat(newProof)
                .startsWith("/api/mobile/workspace/expenses/proofs/")
                .endsWith(".png");
        assertThat(row.get("TotalBillProof3")).isNull();
        assertThat(row.get("ExpenseApprovalstatus")).isEqualTo("0");
        assertThat(row.get("ApprovalHistory"))
                .isEqualTo("[{\"ExpenseApprovalstatus\":1,\"ApprovedBy\":\"Prev\"}]");
        assertThat(row.get("ApprovalRemarks")).isEqualTo("keep");
        assertThat(row.get("ApprovedBy")).isEqualTo("Prev");
        assertThat(row.get("ApprovedDate")).isEqualTo("2026-01-01T00:00:00.000+0000");
        assertThat(row.get("UpdatedBy")).isEqualTo("I00827");
        assertThat((String) row.get("UpdatedDate")).isNotBlank();
        assertThat(row.get("ActivityLocalId")).isEqualTo("");

        String smallItems =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"50\"}]";
        service.submit("i00827", created.id(), smallItems, today.toString(), "", null,
                "[]", null);
        Map<String, Object> cleared = jdbc.queryForMap("""
                SELECT TotalBillProof1, TotalBillProof2, TotalBillProof3
                FROM dbo.Expense WHERE _id = ?
                """, created.id());
        assertThat(cleared.get("TotalBillProof1")).isNull();
        assertThat(cleared.get("TotalBillProof2")).isNull();
        assertThat(cleared.get("TotalBillProof3")).isNull();

        service.submit("i00827", created.id(), smallItems, today.toString(), "", null,
                null, new MultipartFile[]{oldFile});
        String keptProof = jdbc.queryForObject(
                "SELECT TotalBillProof1 FROM dbo.Expense WHERE _id = ?", String.class, created.id());
        service.submit("i00827", created.id(), smallItems, today.toString(), "", null,
                null, null);
        assertThat(jdbc.queryForObject(
                "SELECT TotalBillProof1 FROM dbo.Expense WHERE _id = ?",
                String.class, created.id())).isEqualTo(keptProof);

        MultipartFile[] three = new MultipartFile[]{
                new MockMultipartFile("billPhotos", "1.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("billPhotos", "2.jpg", "image/jpeg", new byte[]{2}),
                new MockMultipartFile("billPhotos", "3.jpg", "image/jpeg", new byte[]{3})
        };
        assertThatThrownBy(() -> service.submit(
                "i00827", created.id(), smallItems, today.toString(), "", null, null, three))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("A maximum of 3 bill photos is allowed.");
    }

    @Test
    void editSubmitRejectsNonOwnerNonPendingExpiredWindowAndAddWindowDate() {
        LocalDate today = LocalDate.now(ZONE);
        insertPendingExpense("E7", "I00827", "I00775", today.toString(),
                "Travel", "[]", "100.0");
        String items =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"120\"}]";

        givenPermission("i00775", false);
        assertThatThrownBy(() -> service.submit(
                "i00775", "E7", items, today.toString(), "", null, null, null))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You can only edit your own expense claims.");

        givenPermission("i00827", false);
        jdbc.update("UPDATE dbo.Expense SET ExpenseApprovalstatus = '1' WHERE _id = 'E7'");
        assertThatThrownBy(() -> service.submit(
                "i00827", "E7", items, today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Only pending expenses can be edited.");

        jdbc.update("""
                UPDATE dbo.Expense SET ExpenseApprovalstatus = '0', ExpenseClaimedOn = ?
                WHERE _id = 'E7'
                """, today.minusDays(8) + "T00:00:00.000+0000");
        assertThatThrownBy(() -> service.submit(
                "i00827", "E7", items, today.toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("This expense can no longer be edited.");

        jdbc.update("UPDATE dbo.Expense SET ExpenseClaimedOn = ? WHERE _id = 'E7'",
                today.minusDays(1) + "T00:00:00.000+0000");
        assertThatThrownBy(() -> service.submit(
                "i00827", "E7", items, today.minusDays(8).toString(), "", null, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Expense date is outside the allowed add window (7 days).");

        assertThatThrownBy(() -> service.submit(
                "i00827", "MISSING", items, today.toString(), "", null, null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Expense not found.");
    }

    @Test
    void editSubmitUpdatesLinkedActivityOnlyWhenProvided() {
        givenPermission("i00827", false);
        LocalDate today = LocalDate.now(ZONE);
        insertActivity("A1", "loc-1", "Seed Demo", "I00827");
        insertActivity("A2", "loc-2", "Farmer Meeting", "I00827");
        String items =
                "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"100\"}]";
        MobileWorkspaceDto.MutationResult created = service.submit(
                "i00827", null, items, today.toString(), "", "A1", null, null);

        MobileWorkspaceDto.MutationResult editedWithout = service.submit(
                "i00827", created.id(), items, today.toString(), "", null, null, null);
        assertThat(editedWithout.message()).isEqualTo("Expense updated successfully.");
        assertThat(jdbc.queryForObject(
                "SELECT ActivityLocalId FROM dbo.Expense WHERE _id = ?",
                String.class, created.id())).isEqualTo("loc-1");

        service.submit("i00827", created.id(), items, today.toString(), "", "A2", null, null);
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT ActivityLocalId, ActivityType FROM dbo.Expense WHERE _id = ?",
                created.id());
        assertThat(row.get("ActivityLocalId")).isEqualTo("loc-2");
        assertThat(row.get("ActivityType")).isEqualTo("Farmer Meeting");

        // Linking to the same activity again is allowed on the same expense.
        MobileWorkspaceDto.MutationResult same = service.submit(
                "i00827", created.id(), items, today.toString(), "", "A2", null, null);
        assertThat(same.message()).isEqualTo("Expense updated successfully.");
    }

    /* ------------------------------------------------------------------ */
    /* Helpers                                                             */
    /* ------------------------------------------------------------------ */

    private void givenPermission(String username, boolean readOnly) {
        when(rbacService.effectivePermissions(username)).thenReturn(new EffectivePermissionsDto(
                "U1", username, "Asha Rao", "RL000002", "Field Officer",
                "TE000001", "TENANT ONE", true, false, 1, 1,
                List.of(new RbacFeatureDto("F1", "FT0031", "EXPENSES", "Expenses",
                        "MO0001", "Mobile", true, true, readOnly, "ROLE"))));
    }

    private void user(String username, String firstName, String lastName, String supervisorId) {
        jdbc.update("""
                INSERT INTO dbo.UserDetails
                (_id, UserName, FirstName, LastName, RoleId, RoleName, TenantId, TenantName,
                 L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                 SupervisorId, IsActive)
                VALUES (?, ?, ?, ?, 'RL000002', 'Field Officer', 'TE000001', 'TENANT ONE',
                        'L1001', 'INDIA', 'L2001', 'SOUTH UNIT 1', 'L30002', 'BELLARY',
                        'L400002', 'BELLARY', 'L500001', 'VILLAGE ONE', ?, '1')
                """, "U-" + username, username, firstName, lastName, supervisorId);
    }

    private void expenseMaster(String typeId, String subTypeId, String typeName, String subTypeName) {
        jdbc.update("""
                INSERT INTO dbo.ExpenseMaster
                (_id, TenantId, ExpenseTypeId, ExpenseType, ExpenseSubTypeId, ExpenseSubType)
                VALUES (?, 'TE000001', ?, ?, ?, ?)
                """, "EM-" + typeId + "-" + subTypeId, typeId,
                "{\"en\":\"" + typeName + "\"}", subTypeId, "{\"en\":\"" + subTypeName + "\"}");
    }

    private void insertPendingExpense(
            String id,
            String userName,
            String supervisor,
            String claimedOn,
            String expenseType,
            String expenseList,
            String total) {
        jdbc.update("""
                INSERT INTO dbo.Expense
                (_id, ExpenseLocalId, UserName, FirstName, ExpenseType, ExpenseTypeId,
                 ExpenseAmount, TotalExpenseAmount, ExpenseClaimedOn, ExpenseApprovalstatus,
                 ExpenseRemarks, SupervisorUserName, ExpenseList, CreatedBy, CreatedDate,
                 UpdatedBy, UpdatedDate, TenantId, TenantName)
                VALUES (?, ?, ?, 'Asha Rao', ?, 'LKP0399', ?, ?, ?, '0', 'Legacy remarks',
                        ?, ?, ?, '2026-12-01T10:00:00.000+0000', '', '', 'TE000001', 'TENANT ONE')
                """, id, "LOC-" + id, userName, expenseType, total, total,
                claimedOn + "T00:00:00.000+0000", supervisor, expenseList, userName);
    }

    private void insertActivity(String id, String localId, String name, String createdBy) {
        jdbc.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, GeneralLocalId, Activity, ActivityValue, GeneralActivity,
                 GeneralActivityValue, DateOfGeneralActivity, BrandValue, CropValue,
                 GeneralActivityVillage, GeneralActivityFarmersCount, GeneralActivityRemarks,
                 JsonData, CreatedBy, TenantId, Status)
                VALUES (?, ?, 'LC0043', 'Farmer Engagement', 'LKP0527', ?,
                        '2026-12-01', '["BrandA"]', '["MAIZE"]', 'Village One', '12', 'Demo',
                        ?, ?, 'TE000001', 'Completed')
                """, id, localId, name,
                "{\"GeneralActivityValue\":\"" + name + "\",\"CropValue\":[\"MAIZE\"]}",
                createdBy);
    }

    private long countExpenses() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM dbo.Expense", Long.class);
        return count == null ? 0 : count;
    }

    private static void cleanUploadDir() throws IOException {
        if (!Files.isDirectory(UPLOAD_DIR)) {
            return;
        }
        try (var stream = Files.list(UPLOAD_DIR)) {
            for (Path path : stream.toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
