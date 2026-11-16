package com.attendance.management.controller;

import com.attendance.management.dto.EmployeeStatsDto;
import com.attendance.management.dto.EmployeeStatsPageDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.service.EmployeeStatsService;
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

@WebMvcTest(EmployeeStatsController.class)
class EmployeeStatsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmployeeStatsService employeeStatsService;

    @Test
    void employeeStatsReturnsPeriodTotalsAndPerEmployeeRows() throws Exception {
        when(employeeStatsService.getEmployeeStats(null, null))
                .thenReturn(new EmployeeStatsPageDto(
                        LocalDate.of(2026, 9, 1),
                        LocalDate.of(2026, 9, 30),
                        30,
                        4,
                        18,
                        1,
                        List.of(new EmployeeStatsDto(
                                "1WZ013",
                                "Ravi Kumar",
                                "West 1",
                                "Pune",
                                "Shivajinagar",
                                "Yeola",
                                "INDIA",
                                12,
                                9,
                                3,
                                42.5))
                ));

        mockMvc.perform(get("/api/attendance/employee-stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startDate").value("2026-09-01"))
                .andExpect(jsonPath("$.endDate").value("2026-09-30"))
                .andExpect(jsonPath("$.periodDays").value(30))
                .andExpect(jsonPath("$.sundays").value(4))
                .andExpect(jsonPath("$.nightHalts").value(18))
                .andExpect(jsonPath("$.employeeCount").value(1))
                .andExpect(jsonPath("$.employees[0].userId").value("1WZ013"))
                .andExpect(jsonPath("$.employees[0].presentDays").value(12))
                .andExpect(jsonPath("$.employees[0].fullDays").value(9))
                .andExpect(jsonPath("$.employees[0].nightHalts").value(3))
                .andExpect(jsonPath("$.employees[0].travelledKms").value(42.5));
    }

    @Test
    void rangeOverTheCapReturnsProblemDetail() throws Exception {
        when(employeeStatsService.getEmployeeStats(
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 6, 1)))
                .thenThrow(new InvalidFilterException(
                        "The attendance statistics range cannot exceed 92 days."));

        mockMvc.perform(get("/api/attendance/employee-stats")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-06-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"))
                .andExpect(jsonPath("$.detail").value(
                        "The attendance statistics range cannot exceed 92 days."));
    }
}
