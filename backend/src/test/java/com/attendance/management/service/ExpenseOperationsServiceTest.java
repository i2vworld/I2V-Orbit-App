package com.attendance.management.service;

import com.attendance.management.dto.ExpenseTransactionDto;
import com.attendance.management.dto.ExpenseWalletsDto;
import com.attendance.management.repository.ExpenseQueryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ExpenseOperationsServiceTest {

    private final ExpenseQueryRepository repository = mock(ExpenseQueryRepository.class);
    private final ExpenseOperationsService service =
            new ExpenseOperationsService(repository, new ObjectMapper());

    @Test
    void walletBalancesCombineOpeningFundingReturnsAndCardSpend() {
        when(repository.findAllWalletTransactions()).thenReturn(List.of(
                transaction("old", "u1", "Asha", "2025-12-31T12:00:00.000+0000",
                        "100", 0, ""),
                transaction("before", "u1", "Asha", "2025-12-31T13:00:00.000+0000",
                        "100", 0, ""),
                transaction("current", "u1", "Asha", "2026-01-10T04:00:00.000+0000",
                        "200", 0, "")));
        when(repository.findAllWalletFunding()).thenReturn(List.of(
                funding("u1", "Asha", "2025-12-31T11:00:00.000+0000", "1000",
                        "virtual_account.transfer.out"),
                funding("u1", "Asha", "2026-01-09T11:00:00.000+0000", "500",
                        "virtual_account.transfer.out"),
                funding("u1", "Asha", "2026-01-10T12:00:00.000+0000", "50",
                        "virtual_account.transfer.in")));
        when(repository.findAllAdvances()).thenReturn(List.of(
                advance("u1", "Asha", "2026-01-10T12:00:00.000+0000", "300", "0"),
                advance("u1", "Asha", "2026-01-11T12:00:00.000+0000", "75", "1")));
        when(repository.findUserRoles()).thenReturn(List.of(
                new ExpenseQueryRepository.UserRoleRecord("u1", "Supervisor")));

        ExpenseWalletsDto result = service.wallets(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));

        assertThat(result.summary().walletCount()).isEqualTo(1);
        assertThat(result.summary().openingBalance()).isEqualTo(800);
        assertThat(result.summary().deposits()).isEqualTo(500);
        assertThat(result.summary().pulledBack()).isEqualTo(50);
        assertThat(result.summary().spent()).isEqualTo(200);
        assertThat(result.summary().availableBalance()).isEqualTo(1050);
        assertThat(result.summary().advanceCount()).isEqualTo(1);
        assertThat(result.summary().advancesIssued()).isEqualTo(300);
        assertThat(result.summary().advanceAdjustments()).isEqualTo(75);
        assertThat(result.wallets().getFirst().closingBalance()).isEqualTo(1050);
    }

    @Test
    void walletTransactionSearchAndSplitStatusFiltersAreApplied() {
        when(repository.findAllWalletTransactions()).thenReturn(List.of(
                transaction("1", "u1", "Asha", "2026-01-10T04:00:00.000+0000",
                        "200", 0,
                        "{\"Activity\":\"Farmer meeting\",\"Expense Types\":\"Travel\"}"),
                transaction("2", "u2", "Ravi", "2026-01-11T04:00:00.000+0000",
                        "350", 2, "")));
        when(repository.findAllWalletFunding()).thenReturn(List.of());
        when(repository.findAllAdvances()).thenReturn(List.of());
        when(repository.findUserRoles()).thenReturn(List.of(
                new ExpenseQueryRepository.UserRoleRecord("u1", "Supervisor"),
                new ExpenseQueryRepository.UserRoleRecord("u2", "Supervisor")));

        var result = service.transactions(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                0, "farmer meeting", 0, 25);

        assertThat(result.totalElements()).isEqualTo(1);
        ExpenseTransactionDto row = result.content().getFirst();
        assertThat(row.employeeName()).isEqualTo("Asha");
        assertThat(row.activity()).isEqualTo("Farmer meeting");
        assertThat(row.expenseType()).isEqualTo("Travel");
        assertThat(row.amount()).isEqualTo(200);
        assertThat(row.splitStatus()).isZero();
    }

    private static ExpenseQueryRepository.WalletTransactionRecord transaction(
            String id, String user, String name, String date, String amount,
            int splitStatus, String customFields) {
        return new ExpenseQueryRepository.WalletTransactionRecord(
                id, user, name, "9999999999", date, amount, "INR", "SPEND",
                null, null, null, null, null, null, null,
                "Merchant", null, "Pune", null, null, "txn-" + id,
                splitStatus, customFields, "WEST 1", "PUNE", "Hinjewadi");
    }

    private static ExpenseQueryRepository.FundingRecord funding(
            String user, String name, String date, String amount, String event) {
        return new ExpenseQueryRepository.FundingRecord(
                user, name, null, date, amount, event, null, "Supervisor",
                "WEST 1", "PUNE", "Hinjewadi", "North");
    }

    private static ExpenseQueryRepository.AdvanceRecord advance(
            String user, String name, String date, String amount, String type) {
        return new ExpenseQueryRepository.AdvanceRecord(
                user, name, date, amount, type, "Supervisor",
                "WEST 1", "PUNE", "Hinjewadi", "North");
    }
}

