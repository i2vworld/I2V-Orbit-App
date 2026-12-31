package com.attendance.management.dto;

import java.time.LocalDate;

/**
 * One raw dbo.ExpenseTracker line for the monthly MIS export.
 *
 * <p>The source table stores dates and amounts as text. The service normalises
 * the date, amount and report month/year before returning this row.</p>
 */
public record ExpenseMisRow(
        LocalDate date,
        String month,
        int year,
        String squad,
        String territory,
        String category,
        String description,
        String vendor,
        double amount) {
}
