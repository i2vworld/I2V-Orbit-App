package com.attendance.management.controller;

import com.attendance.management.dto.LeaveDto;
import com.attendance.management.dto.LeaveFilterOptionsDto;
import com.attendance.management.dto.LeaveNotificationDto;
import com.attendance.management.dto.LeaveNotificationResponseDto;
import com.attendance.management.dto.LeavePageResponse;
import com.attendance.management.dto.LeaveStatsDto;
import com.attendance.management.service.LeaveService;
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

@WebMvcTest(LeaveController.class)
class LeaveControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LeaveService leaveService;

    @Test
    void leavesReturnTheMappedPage() throws Exception {
        LeaveDto row = new LeaveDto(
                "id-1", "U1", "Alice", "Field Officer", "South", "Alpha", "North",
                "FOT 1", LocalDate.of(2026, 9, 28), LocalDate.of(2026, 9, 29), 2,
                "Casual Leave", "M1", "Manager One", LocalDate.of(2026, 9, 27),
                1, "Supervisor Approved", "Family function", "");
        LeavePageResponse response = new LeavePageResponse(
                List.of(row), 0, 25, 1, 1, true, true,
                new LeaveStatsDto(1, 0, 1, 0, 0, 0),
                new LeaveFilterOptionsDto(
                        List.of("South"), List.of("Alpha"), List.of("North"),
                        List.of("FOT 1"), List.of("Field Officer"),
                        List.of("Casual Leave")));

        when(leaveService.getLeaves(
                "South", "Alpha", null, null, null, null, null, null, null, 1,
                LocalDate.of(2026, 9, 28), LocalDate.of(2026, 10, 1), null, 0, 25))
                .thenReturn(response);

        mockMvc.perform(get("/api/attendance/leaves")
                        .param("unit", "South")
                        .param("squad", "Alpha")
                        .param("status", "1")
                        .param("startDate", "2026-09-28")
                        .param("endDate", "2026-10-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].employeeName").value("Alice"))
                .andExpect(jsonPath("$.content[0].leaveDays").value(2))
                .andExpect(jsonPath("$.content[0].statusLabel").value("Supervisor Approved"))
                .andExpect(jsonPath("$.stats.total").value(1))
                .andExpect(jsonPath("$.options.units[0]").value("South"));
    }

    @Test
    void notificationsReturnPendingLeaveAlerts() throws Exception {
        when(leaveService.notifications()).thenReturn(new LeaveNotificationResponseDto(
                1,
                List.of(new LeaveNotificationDto(
                        "id-1-0", "id-1", "leave", "Leave approval required",
                        "Alice", "U1", LocalDate.of(2026, 9, 28),
                        "2026-09-28T04:00:00.000Z", "Not approved", true))));

        mockMvc.perform(get("/api/attendance/leaves/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1))
                .andExpect(jsonPath("$.items[0].typeLabel")
                        .value("Leave approval required"))
                .andExpect(jsonPath("$.items[0].requester").value("Alice"));
    }

    @Test
    void invalidStatusReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/api/attendance/leaves")
                        .param("status", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }
}
