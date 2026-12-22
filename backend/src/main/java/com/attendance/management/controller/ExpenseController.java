package com.attendance.management.controller;

import com.attendance.management.dto.ExpenseDashboardDto;
import com.attendance.management.dto.ExpenseAnalyticsDto;
import com.attendance.management.dto.ExpenseClaimDto;
import com.attendance.management.dto.ExpenseMisRow;
import com.attendance.management.dto.ExpenseReportDto;
import com.attendance.management.dto.ExpenseTransactionDto;
import com.attendance.management.dto.ExpenseWalletAnalyticsDto;
import com.attendance.management.dto.ExpenseWalletsDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.service.ExpenseOperationsService;
import com.attendance.management.service.ExpenseService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** Read-only expense overview used by the Expense workspace. */
@RestController
@RequestMapping("/api/expenses")
@Validated
public class ExpenseController {

    private final ExpenseService expenseService;
    private final ExpenseOperationsService operationsService;

    public ExpenseController(
            ExpenseService expenseService,
            ExpenseOperationsService operationsService) {
        this.expenseService = expenseService;
        this.operationsService = operationsService;
    }

    @GetMapping("/dashboard")
    public ExpenseDashboardDto dashboard(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return expenseService.dashboard(startDate, endDate);
    }

    @GetMapping("/wallets")
    public ExpenseWalletsDto wallets(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return operationsService.wallets(startDate, endDate);
    }

    @GetMapping("/wallet-analytics")
    public ExpenseWalletAnalyticsDto walletAnalytics(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return operationsService.walletAnalytics(startDate, endDate);
    }

    @GetMapping("/transactions")
    public PageResponse<ExpenseTransactionDto> transactions(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) @Min(0) @Max(10) Integer splitStatus,
            @RequestParam(required = false) @Size(max = 160) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size) {
        return operationsService.transactions(
                startDate, endDate, splitStatus, search, page, size);
    }

    @GetMapping("/claims")
    public PageResponse<ExpenseClaimDto> claims(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) @Size(max = 40) String status,
            @RequestParam(required = false) @Size(max = 160) String search,
            @RequestParam(required = false) @Size(max = 160) String userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size) {
        return expenseService.claims(startDate, endDate, status, search, userId, page, size);
    }

    @GetMapping("/report")
    public ExpenseReportDto report(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) @Min(1) @Max(12) Integer month,
            @RequestParam(defaultValue = "false") boolean ytd) {
        return expenseService.report(year, month, ytd);
    }

    @GetMapping("/mis")
    public List<ExpenseMisRow> mis(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return expenseService.mis(startDate, endDate);
    }

    @GetMapping("/analytics")
    public ExpenseAnalyticsDto analytics(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) @Size(max = 32) String view,
            @RequestParam(required = false) @Size(max = 120) String unit,
            @RequestParam(required = false) @Size(max = 120) String squad,
            @RequestParam(required = false) @Size(max = 120) String territory,
            @RequestParam(required = false) @Size(max = 120) String fot,
            @RequestParam(required = false) @Size(max = 160) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "100") @Min(1) @Max(200) int size) {
        return expenseService.analytics(
                startDate, endDate, view, unit, squad, territory, fot, search, page, size);
    }
}
