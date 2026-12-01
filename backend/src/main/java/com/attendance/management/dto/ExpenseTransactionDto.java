package com.attendance.management.dto;

import java.time.LocalDate;
import java.util.List;

/** Read-only card-spend event from dbo.WalletTransactions. */
public record ExpenseTransactionDto(
        String id,
        String transactionId,
        String employeeId,
        String employeeName,
        String phone,
        LocalDate date,
        double amount,
        String currency,
        String expenseType,
        String activity,
        String product,
        String crop,
        String unit,
        String squad,
        String territory,
        String fot,
        String merchant,
        String merchantUpi,
        String location,
        String remarks,
        int splitStatus,
        List<String> attachments) {
}
