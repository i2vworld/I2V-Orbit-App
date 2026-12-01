package com.attendance.management.controller;

import com.attendance.management.dto.ExpenseDashboardDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.service.ExpenseOperationsService;
import com.attendance.management.service.ExpenseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ExpenseController.class)
class ExpenseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExpenseService expenseService;

    @MockitoBean
    private ExpenseOperationsService operationsService;

    @Test
    void dashboardReturnsTheSelectedRangeAndKpis() throws Exception {
        when(expenseService.dashboard(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 9, 29)))
                .thenReturn(new ExpenseDashboardDto(
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 9, 29),
                        LocalDate.of(2025, 11, 21),
                        LocalDate.of(2026, 9, 29),
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 6, 30),
                        new ExpenseDashboardDto.ClaimSummary(
                                4, 2150, 1, 500, 2, 1350, 1, 300, 537.5, 2),
                        new ExpenseDashboardDto.SpendSummary(
                                17500, 3, 2, 2, 2, 5833.33),
                        List.of(new ExpenseDashboardDto.MonthPoint("2026-01", 10000, 1350, 2)),
                        List.of(new ExpenseDashboardDto.Bucket("Manpower", 12500, 2)),
                        List.of(new ExpenseDashboardDto.Bucket("Farmer meeting", 12500, 2)),
                        List.of(new ExpenseDashboardDto.Bucket("No product linked", 17500, 3)),
                        List.of(new ExpenseDashboardDto.Bucket("No crop linked", 17500, 3)),
                        List.of(new ExpenseDashboardDto.Bucket("CP", 5000, 1)),
                        List.of(new ExpenseDashboardDto.Bucket("WEST 1", 12500, 2)),
                        List.of("Farmer meeting"),
                        List.of(new ExpenseDashboardDto.ActivityTerritoryRow(
                                "WEST 1", 12500, 2,
                                List.of(new ExpenseDashboardDto.Bucket("Farmer meeting", 12500, 2)))),
                        List.of(
                                new ExpenseDashboardDto.StatusBucket(
                                        "pending_submission", "Pending submission", 0, 0),
                                new ExpenseDashboardDto.StatusBucket("submitted", "Submitted", 0, 0),
                                new ExpenseDashboardDto.StatusBucket(
                                        "ops", "Ops manager approved", 1, 500),
                                new ExpenseDashboardDto.StatusBucket("finance", "Finance approved", 2, 1350),
                                new ExpenseDashboardDto.StatusBucket("rejected", "Rejected", 1, 300)),
                        List.of(new ExpenseDashboardDto.Spender("u1", "Asha", "PUNE", 1650, 3)),
                        List.of(new ExpenseDashboardDto.ClaimRow(
                                "c1", "u1", "Asha", LocalDate.of(2026, 1, 15),
                                "Travel", 1250, "finance", "Finance approved"))));

        mockMvc.perform(get("/api/expenses/dashboard")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-09-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startDate").value("2026-01-01"))
                .andExpect(jsonPath("$.endDate").value("2026-09-29"))
                .andExpect(jsonPath("$.claims.total").value(2150))
                .andExpect(jsonPath("$.spend.total").value(17500))
                .andExpect(jsonPath("$.categories[0].label").value("Manpower"))
                .andExpect(jsonPath("$.statuses[3].key").value("finance"))
                .andExpect(jsonPath("$.topSpenders[0].name").value("Asha"))
                .andExpect(jsonPath("$.recentClaims[0].status").value("Finance approved"));
    }

    @Test
    void reversedRangeReturnsProblemDetail() throws Exception {
        when(expenseService.dashboard(
                LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 1)))
                .thenThrow(new InvalidFilterException(
                        "startDate must be on or before endDate."));

        mockMvc.perform(get("/api/expenses/dashboard")
                        .param("startDate", "2026-09-29")
                        .param("endDate", "2026-09-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"));
    }
}
