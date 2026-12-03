package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/** Read-only cashbook view, with digital wallets and cash advances reported separately. */
public record ExpenseWalletsDto(
        LocalDate startDate,
        LocalDate endDate,
        Summary summary,
        List<Wallet> wallets,
        List<Advance> advances) {

    public record Summary(
            long walletCount,
            double openingBalance,
            double deposits,
            double pulledBack,
            double spent,
            double availableBalance,
            long advanceCount,
            double advancesIssued,
            double advanceAdjustments) {
    }

    public record Wallet(
            String employeeId,
            String employeeName,
            String phone,
            String unit,
            String squad,
            String territory,
            double openingBalance,
            double deposits,
            double pulledBack,
            double spent,
            double closingBalance,
            long spendCount) {
    }

    public record Advance(
            String employeeId,
            String employeeName,
            LocalDate date,
            double amount,
            String type,
            String unit,
            String squad,
            String territory,
            String fot) {
    }
}
