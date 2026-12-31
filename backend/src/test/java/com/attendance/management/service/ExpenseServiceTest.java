package com.attendance.management.service;

import com.attendance.management.dto.ExpenseDashboardDto;
import com.attendance.management.dto.ExpenseAnalyticsDto;
import com.attendance.management.dto.ExpenseReportDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.ExpenseQueryRepository;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExpenseServiceTest {

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final ExpenseQueryRepository repository = mock(ExpenseQueryRepository.class);
    private final ExpenseService service = new ExpenseService(
            repository,
            mapper,
            new SnapshotCache(mapper, "", 300_000, 20));

    @BeforeEach
    @AfterEach
    void clearWorkspaceScope() {
        SecurityContextHolder.clearContext();
    }

    private static void useScope(WorkspaceAccess access) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "test-token"));
    }

    @Test
    void dashboardCombinesClaimsAndTrackedSpendForTheRange() {
        when(repository.findAllClaims()).thenReturn(List.of(
                claim("c1", "u1", "Asha", "2026-01-15T10:00:00.000+0000", 3,
                        "WEST 1", "PUNE",
                        "[{\"ExpenseType\":{\"en\":\"Travel\"},\"ExpenseAmount\":1000},"
                                + "{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":250}]"),
                claim("c2", "u2", "Ravi", "2026-02-10T18:30:00.000+0000", 2,
                        "SOUTH UNIT 1", "BELLARY",
                        "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":500}]"),
                claim("c3", "u1", "Asha", "2026-02-05T05:00:00.000+0000", 4,
                        "WEST 1", "PUNE",
                        "[{\"ExpenseType\":{\"en\":\"Courier\"},\"ExpenseAmount\":300}]"),
                claim("c5", "u1", "Asha", "2025-12-31T18:30:00.000+0000", 3,
                        "WEST 1", "PUNE",
                        "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":100}]"),
                claim("c4", "u3", "Meera", "2026-04-01T05:00:00.000+0000", 0,
                        "SOUTH UNIT 1", "GUNTAKAL",
                        "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":200}]")));
        when(repository.findAllSpendRows()).thenReturn(List.of(
                spend("2026-01-15T00:00:00.000+0000", "Manpower", "Manpower", "WEST 1", "10000"),
                spend("2026-02-20T00:00:00.000+0000", "Branding & Visibility", "CP",
                        "SOUTH UNIT 1", "5000"),
                spend("2026-02-21T00:00:00.000+0000", "Manpower", "Manpower", "WEST 1", "2500"),
                spend("2026-07-01T00:00:00.000+0000", "Launch", "Seed", "WEST 2", "9999")));

        ExpenseDashboardDto dashboard = service.dashboard(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28));

        assertThat(dashboard.startDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(dashboard.endDate()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(dashboard.claims().count()).isEqualTo(4);
        assertThat(dashboard.claims().total()).isEqualTo(2150);
        assertThat(dashboard.claims().pendingCount()).isEqualTo(1);
        assertThat(dashboard.claims().pending()).isEqualTo(500);
        assertThat(dashboard.claims().approvedCount()).isEqualTo(2);
        assertThat(dashboard.claims().approved()).isEqualTo(1350);
        assertThat(dashboard.claims().rejectedCount()).isEqualTo(1);
        assertThat(dashboard.claims().rejected()).isEqualTo(300);
        assertThat(dashboard.claims().average()).isEqualTo(537.5);
        assertThat(dashboard.claims().activeSpenders()).isEqualTo(2);

        assertThat(dashboard.spend().total()).isEqualTo(17500);
        assertThat(dashboard.spend().rows()).isEqualTo(3);
        assertThat(dashboard.spend().categories()).isEqualTo(2);
        assertThat(dashboard.spend().segments()).isEqualTo(2);
        assertThat(dashboard.spend().territories()).isEqualTo(2);

        assertThat(dashboard.categories()).extracting(ExpenseDashboardDto.Bucket::label)
                .containsExactly("Manpower", "Branding & Visibility");
        assertThat(dashboard.categories().getFirst().amount()).isEqualTo(12500);
        assertThat(dashboard.statuses()).extracting(ExpenseDashboardDto.StatusBucket::key)
                .containsExactly(
                        "pending_submission", "submitted", "ops", "finance", "rejected");
        assertThat(dashboard.statuses().get(3).amount()).isEqualTo(1350);
        assertThat(dashboard.topSpenders()).extracting(ExpenseDashboardDto.Spender::name)
                .containsExactly("Asha", "Ravi");
        assertThat(dashboard.topSpenders().getFirst().amount()).isEqualTo(1650);

        assertThat(dashboard.monthlyTrend()).hasSize(2);
        assertThat(dashboard.monthlyTrend().getFirst().month()).isEqualTo("2026-01");
        assertThat(dashboard.monthlyTrend().getFirst().spend()).isEqualTo(10000);
        assertThat(dashboard.monthlyTrend().getFirst().claims()).isEqualTo(1350);
        assertThat(dashboard.monthlyTrend().getFirst().claimCount()).isEqualTo(2);
        assertThat(dashboard.monthlyTrend().get(1).spend()).isEqualTo(7500);
        assertThat(dashboard.monthlyTrend().get(1).claims()).isEqualTo(800);

        assertThat(dashboard.recentClaims()).extracting(ExpenseDashboardDto.ClaimRow::id)
                .containsExactly("c2", "c3", "c1", "c5");
        assertThat(dashboard.recentClaims().getFirst().date()).isEqualTo(LocalDate.of(2026, 2, 11));
        assertThat(dashboard.recentClaims().getFirst().type()).isEqualTo("Food");
    }

    @Test
    void dashboardDefaultsToTheYearOfTheLatestClaim() {
        when(repository.findAllClaims()).thenReturn(List.of(
                claim("c1", "u1", "Asha", "2025-11-21T12:42:54.311+0000", 3,
                        "WEST 1", "PUNE",
                        "[{\"ExpenseType\":{\"en\":\"Travel\"},\"ExpenseAmount\":1000}]"),
                claim("c2", "u2", "Ravi", "2026-09-29T08:18:24.706+0000", 0,
                        "SOUTH UNIT 1", "BELLARY",
                        "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":500}]")));
        when(repository.findAllSpendRows()).thenReturn(List.of());

        ExpenseDashboardDto dashboard = service.dashboard(null, null);

        assertThat(dashboard.startDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(dashboard.endDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(dashboard.claims().count()).isEqualTo(1);
        assertThat(dashboard.claims().total()).isEqualTo(500);
        assertThat(dashboard.earliestClaimDate()).isEqualTo(LocalDate.of(2025, 11, 21));
        assertThat(dashboard.latestClaimDate()).isEqualTo(LocalDate.of(2026, 9, 29));
    }

    @Test
    void reversedRangeIsRejectedBeforeAnyScan() {
        when(repository.findAllClaims()).thenReturn(List.of());
        when(repository.findAllSpendRows()).thenReturn(List.of());

        assertThatThrownBy(() -> service.dashboard(
                LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 1)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("startDate");
    }

    @Test
    void claimsAreSearchableAndFilterableByApprovalStage() {
        when(repository.findAllClaims()).thenReturn(List.of(
                claim("c1", "u1", "Asha", "2026-01-15T10:00:00.000+0000", 3,
                        "WEST 1", "PUNE",
                        "[{\"ExpenseType\":{\"en\":\"Travel\"},\"ExpenseAmount\":1000}]"),
                claim("c2", "u2", "Ravi", "2026-01-16T10:00:00.000+0000", 1,
                        "SOUTH UNIT 1", "BELLARY",
                        "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":500}]")));
        when(repository.findAllSpendRows()).thenReturn(List.of());

        var result = service.claims(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                "finance", "asha", 0, 25);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content().getFirst().name()).isEqualTo("Asha");
        assertThat(result.content().getFirst().status()).isEqualTo("Finance approved");
        assertThat(result.content().getFirst().amount()).isEqualTo(1000);
    }

    @Test
    void claimsIncludeFlatBillProofLinksWhenExpenseListProofsAreEmpty() {
        String billOne = "https://files.example.test/bill-one.pdf";
        String billTwo = "https://files.example.test/bill-two.jpg";
        when(repository.findAllClaims()).thenReturn(List.of(new ExpenseQueryRepository.ClaimRecord(
                "claim-1", "u1", "Asha", "2026-08-24T14:45:00.000+0000", 1,
                "WEST 1", "PUNE", "PUNE",
                "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":14200,"
                        + "\"ExpenseProof1\":null,\"ExpenseProof2\":null}]",
                null, null, null, null, null, null, "Food", "14200", null,
                null, null, billOne, billTwo, null)));
        when(repository.findAllSpendRows()).thenReturn(List.of());

        var result = service.claims(
                LocalDate.of(2026, 8, 24), LocalDate.of(2026, 8, 24),
                null, null, 0, 25);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst().receipts()).containsExactly(billOne, billTwo);
    }

    @Test
    void claimsIncludeRelativeMobileProofUrlsAndRejectUnsafeLinks() {
        String relativeProof = "/api/mobile/workspace/expenses/proofs/mobile-bill.jpeg";
        when(repository.findAllClaims()).thenReturn(List.of(new ExpenseQueryRepository.ClaimRecord(
                "claim-relative", "u1", "Asha", "2026-12-31T10:44:48.658+0530", 0,
                "WEST 1", "PUNE", "PUNE",
                "[{\"ExpenseType\":{\"en\":\"Stationary\"},\"ExpenseAmount\":4500}]",
                null, null, null, null, null, null, "Stationary", "4500", null,
                "javascript:alert(1)", "//evil.example/bill.jpg", relativeProof, null, null)));
        when(repository.findAllSpendRows()).thenReturn(List.of());

        var result = service.claims(
                LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 31),
                null, null, 0, 25);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst().receipts()).containsExactly(relativeProof);
    }

    @Test
    void expenseAnalyticsGroupsTheSelectedRangeAndAppliesGeoFilters() {
        when(repository.findAllClaims()).thenReturn(List.of());
        when(repository.findAllSpendRows()).thenReturn(List.of(
                spend("2026-01-15T00:00:00.000+0000", "Manpower", "Manpower", "WEST 1", "10000"),
                spend("2026-01-20T00:00:00.000+0000", "Branding", "CP", "WEST 2", "5000"),
                spend("2026-02-20T00:00:00.000+0000", "Manpower", "Manpower", "WEST 1", "2500")));

        var result = service.analytics(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28),
                "month", "WEST 1", null, null, null, null, 0, 100);

        assertThat(result.totalRows()).isEqualTo(2);
        assertThat(result.totalAmount()).isEqualTo(12500);
        assertThat(result.units()).contains("WEST 1", "WEST 2");
        assertThat(result.groups()).extracting(ExpenseAnalyticsDto.Bucket::label)
                .containsExactly("2026-01", "2026-02");
        assertThat(result.rows()).hasSize(2);
    }

    @Test
    void spendReportUsesSourceMonthAndYearInsteadOfUtcExpenseDate() {
        when(repository.findAllClaims()).thenReturn(List.of());
        when(repository.findAllSpendRows()).thenReturn(List.of(
                new ExpenseQueryRepository.SpendRecord(
                        "2026-05-31T18:30:00.000+0000", "Activity", "CP",
                        "WEST 1", "BHOPAL", "Sagar", "FOT 1", null, null,
                        "Manpower", "10000", "Van", "6", "2026"),
                new ExpenseQueryRepository.SpendRecord(
                        "2026-06-15T00:00:00.000+0000", "Manpower", "Seed",
                        "WEST 2", "INDORE", "Guna", "FOT 2", null, null,
                        "Vendor B", "5000", "Meals", "6", "2026"),
                new ExpenseQueryRepository.SpendRecord(
                        "2026-06-20T00:00:00.000+0000", "Activity", "CP",
                        "WEST 1", "BHOPAL", "Sagar", "FOT 1", null, null,
                        "Vendor C", "9000", "Excluded May row", "5", "2026")));

        var report = service.report(2026, 6, false);

        assertThat(report.rowCount()).isEqualTo(2);
        assertThat(report.totalSpend()).isEqualTo(15000);
        assertThat(report.squadCount()).isEqualTo(2);
        assertThat(report.territoryCount()).isEqualTo(2);
        assertThat(report.categories()).extracting(ExpenseReportDto.Bucket::label)
                .containsExactly("Activity", "Manpower");
        assertThat(report.particulars()).extracting(ExpenseReportDto.Bucket::label)
                .containsExactly("Van", "Meals");
        assertThat(report.vendors()).extracting(ExpenseReportDto.Bucket::label)
                .containsExactly("Manpower", "Vendor B");
    }

    @Test
    void misRowsRemoveExactDuplicatesAndSumFotSplitsIntoOneExpenseRow() {
        when(repository.findAllClaims()).thenReturn(List.of());
        ExpenseQueryRepository.SpendRecord duplicateOne = new ExpenseQueryRepository.SpendRecord(
                "2026-06-15T00:00:00.000+0000", "Branding & Visibility", "Corn",
                "WEST 1", "CHHINDWARA", "Chhindwara South", "CHAURAI KHAS", null, null,
                "Direct Touch Advertising Agency", "3071.47", "Van", "6", "2026");
        ExpenseQueryRepository.SpendRecord duplicateTwo = new ExpenseQueryRepository.SpendRecord(
                "2026-06-15T00:00:00.000+0000", "Branding & Visibility", "Corn",
                "WEST 1", "CHHINDWARA", "Chhindwara South", "CHAURAI KHAS", null, null,
                "Direct Touch Advertising Agency", "3071.47", "Van", "6", "2026");
        ExpenseQueryRepository.SpendRecord differentFot = new ExpenseQueryRepository.SpendRecord(
                "2026-06-15T00:00:00.000+0000", "Branding & Visibility", "Corn",
                "WEST 1", "CHHINDWARA", "Chhindwara South", "BISAPUR(MP)", null, null,
                "Direct Touch Advertising Agency", "3071.47", "Van", "6", "2026");
        when(repository.findAllSpendRows()).thenReturn(List.of(duplicateOne, duplicateTwo, differentFot));

        var rows = service.mis(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30));

        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().month()).isEqualTo("Jun");
        assertThat(rows.getFirst().date()).isEqualTo(LocalDate.of(2026, 6, 15));
        assertThat(rows.getFirst().squad()).isEqualTo("CHHINDWARA");
        assertThat(rows.getFirst().territory()).isEqualTo("Chhindwara South");
        assertThat(rows.getFirst().amount()).isEqualTo(6142.94);
    }

    @Test
    void nonManagerScopeSeesOnlyOwnClaimsAndNeverCompanyTrackedSpend() {
        when(repository.findAllClaims()).thenReturn(List.of(
                claim("c1", "u1", "Asha", "2026-01-15T10:00:00.000+0000", 3,
                        "WEST 1", "PUNE",
                        "[{\"ExpenseType\":{\"en\":\"Travel\"},\"ExpenseAmount\":1000}]"),
                claim("c2", "u2", "Ravi", "2026-02-10T18:30:00.000+0000", 2,
                        "SOUTH UNIT 1", "BELLARY",
                        "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":500}]")));
        when(repository.findAllSpendRows()).thenReturn(List.of(
                spend("2026-01-15T00:00:00.000+0000", "Manpower", "Manpower", "WEST 1", "10000"),
                spend("2026-02-20T00:00:00.000+0000", "Branding", "CP", "SOUTH UNIT 1", "5000")));

        // Prime the caller context with the admin view first; the employee
        // request must not reuse that global snapshot cache entry.
        ExpenseDashboardDto adminDashboard = service.dashboard(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28));
        assertThat(adminDashboard.claims().count()).isEqualTo(2);
        assertThat(adminDashboard.spend().total()).isEqualTo(15000);

        useScope(WorkspaceAccess.employee("u1"));
        ExpenseDashboardDto dashboard = service.dashboard(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28));

        assertThat(dashboard.claims().count()).isEqualTo(1);
        assertThat(dashboard.claims().total()).isEqualTo(1000);
        assertThat(dashboard.spend().total()).isZero();
        assertThat(dashboard.spend().rows()).isZero();
        assertThat(dashboard.earliestSpendDate()).isNull();
        assertThat(dashboard.latestSpendDate()).isNull();
        assertThat(dashboard.topSpenders()).extracting(ExpenseDashboardDto.Spender::userId)
                .containsExactly("u1");
        assertThat(dashboard.recentClaims()).extracting(ExpenseDashboardDto.ClaimRow::userId)
                .containsExactly("u1");

        var claims = service.claims(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28),
                null, null, 0, 25);
        assertThat(claims.content()).extracting(c -> c.userId()).containsExactly("u1");
        var otherUserClaims = service.claims(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28),
                null, null, "u2", 0, 25);
        assertThat(otherUserClaims.totalElements()).isZero();
        assertThat(service.mis(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28))).isEmpty();
        assertThat(service.analytics(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28),
                "month", null, null, null, null, null, 0, 100).totalRows()).isZero();
        assertThat(service.report(2026, 1, false).totalSpend()).isZero();
    }

    @Test
    void supervisorScopeSeesOnlyVisibleTeamClaims() {
        when(repository.findAllClaims()).thenReturn(List.of(
                claim("c1", "u1", "Asha", "2026-01-15T10:00:00.000+0000", 3,
                        "WEST 1", "PUNE",
                        "[{\"ExpenseType\":{\"en\":\"Travel\"},\"ExpenseAmount\":1000}]"),
                claim("c2", "u2", "Ravi", "2026-02-10T18:30:00.000+0000", 2,
                        "SOUTH UNIT 1", "BELLARY",
                        "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":500}]"),
                claim("c3", "u3", "Meera", "2026-02-11T10:00:00.000+0000", 3,
                        "WEST 1", "PUNE",
                        "[{\"ExpenseType\":{\"en\":\"Food\"},\"ExpenseAmount\":300}]")));
        when(repository.findAllSpendRows()).thenReturn(List.of());

        useScope(new WorkspaceAccess(
                "sup1", WorkspaceRole.SUPERVISOR, false,
                Set.of("sup1", "u1", "u2"), null, null));

        var claims = service.claims(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28),
                null, null, 0, 25);
        assertThat(claims.content()).extracting(c -> c.userId())
                .containsExactly("u2", "u1");
        assertThat(service.dashboard(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28))
                .claims().total()).isEqualTo(1500);
    }

    private static ExpenseQueryRepository.ClaimRecord claim(
            String id,
            String userId,
            String firstName,
            String claimedOn,
            int status,
            String l2,
            String l3,
            String expenseList) {
        return new ExpenseQueryRepository.ClaimRecord(
                id, userId, firstName, claimedOn, status, l2, l3, l2, expenseList);
    }

    private static ExpenseQueryRepository.SpendRecord spend(
            String date,
            String category,
            String segment,
            String l2,
            String amount) {
        return new ExpenseQueryRepository.SpendRecord(
                date, category, segment, l2, l2, l2, l2, null, null, null, amount);
    }
}
