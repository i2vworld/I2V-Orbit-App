package com.attendance.management.controller;

import com.attendance.management.dto.AttendanceMetaDto;
import com.attendance.management.dto.HierarchyNodeDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.dto.StatusOptionDto;
import com.attendance.management.service.AttendanceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AttendanceController.class)
class AttendanceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AttendanceService attendanceService;

    @Test
    void metaReturnsTheLatestDataDateAndStatuses() throws Exception {
        when(attendanceService.getMeta()).thenReturn(new AttendanceMetaDto(
                LocalDate.of(2010, 1, 1),
                LocalDate.of(2026, 9, 29),
                LocalDate.of(2026, 9, 29),
                167_421,
                1_111,
                List.of(new StatusOptionDto("FullDay", "FullDay", 102_532))
        ));

        mockMvc.perform(get("/api/attendance/meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latestDate").value("2026-09-29"))
                .andExpect(jsonPath("$.recordCount").value(167421))
                .andExpect(jsonPath("$.employeeCount").value(1111))
                .andExpect(jsonPath("$.statuses[0].value").value("FullDay"));
    }

    @Test
    void unitsPassTheOptionalRangeToTheService() throws Exception {
        when(attendanceService.getUnits(any(), any())).thenReturn(List.of(
                new HierarchyNodeDto("L2002", "West 1", 336, 329, 9, 338, 97, 310)
        ));

        mockMvc.perform(get("/api/attendance/units")
                        .param("startDate", "2026-09-29")
                        .param("endDate", "2026-09-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("L2002"))
                .andExpect(jsonPath("$[0].presentPercent").value(97))
                .andExpect(jsonPath("$[0].locationCount").value(310));
    }

    @Test
    void missingSquadUnitIdReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/api/attendance/squads"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Missing parameter"))
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("unitId")));
    }

    @Test
    void invalidDateReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/api/attendance/units")
                        .param("startDate", "29-09-2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid parameter"))
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("yyyy-MM-dd")));
    }

    @Test
    void oversizedPageSizeReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/api/attendance/records")
                        .param("startDate", "2026-09-29")
                        .param("endDate", "2026-09-29")
                        .param("size", "201"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }

    @Test
    void recordsPassTheBlankHierarchyFlagToTheService() throws Exception {
        when(attendanceService.getRecords(
                any(), any(), any(), anyBoolean(), any(), any(), any(), any(), anyInt(), anyInt()))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true, true));

        mockMvc.perform(get("/api/attendance/records")
                        .param("startDate", "2026-09-29")
                        .param("endDate", "2026-09-29")
                        .param("blankHierarchy", "true"))
                .andExpect(status().isOk());

        verify(attendanceService).getRecords(
                isNull(), isNull(), isNull(), eq(true), isNull(), isNull(),
                eq(LocalDate.of(2026, 9, 29)), eq(LocalDate.of(2026, 9, 29)),
                eq(0), eq(20));
    }

    @Test
    void unknownApiEndpointReturns404ProblemDetail() throws Exception {
        mockMvc.perform(get("/api/attendance/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not found"));
    }

    @Test
    void corsPreflightAllowsTheLocalFrontendOnly() throws Exception {
        mockMvc.perform(options("/api/attendance/meta")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                        "http://localhost:5173"));
    }
}
