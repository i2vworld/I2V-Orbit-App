package com.attendance.management.controller;

import com.attendance.management.dto.MobileGrievanceDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileGrievanceService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileGrievanceController.class)
class MobileGrievanceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileGrievanceService service;

    @BeforeEach
    void authenticate() {
        WorkspaceAccess access = WorkspaceAccess.employee("ruser");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "token", List.of()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listUsesAuthenticatedUserAndStatusFilter() throws Exception {
        when(service.grievances("ruser", "0")).thenReturn(new MobileGrievanceDto.GrievancePage(List.of(
                new MobileGrievanceDto.GrievanceRow(
                        "G1", "Payroll", "Salary delay", "Not credited", "HIGH",
                        "0", "Open", null, "2026-12-29T08:18:59.098+0000",
                        "2026-12-29T08:18:59.098+0000"))));

        mockMvc.perform(get("/api/mobile/workspace/grievances").param("status", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("G1"))
                .andExpect(jsonPath("$.content[0].category").value("Payroll"))
                .andExpect(jsonPath("$.content[0].subject").value("Salary delay"))
                .andExpect(jsonPath("$.content[0].description").value("Not credited"))
                .andExpect(jsonPath("$.content[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.content[0].status").value("0"))
                .andExpect(jsonPath("$.content[0].statusLabel").value("Open"))
                .andExpect(jsonPath("$.content[0].resolutionRemarks").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-12-29T08:18:59.098+0000"));

        verify(service).grievances("ruser", "0");
    }

    @Test
    void createSubmitsBodyAndReturnsIdAndMessage() throws Exception {
        when(service.create(eq("ruser"), any())).thenReturn(
                new MobileWorkspaceDto.MutationResult("G9", "Grievance submitted successfully."));

        mockMvc.perform(post("/api/mobile/workspace/grievances")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Payroll","subject":"Salary delay","description":"Not credited","priority":"HIGH"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("G9"))
                .andExpect(jsonPath("$.message").value("Grievance submitted successfully."));

        ArgumentCaptor<MobileGrievanceDto.GrievanceCreateRequest> captor =
                ArgumentCaptor.forClass(MobileGrievanceDto.GrievanceCreateRequest.class);
        verify(service).create(eq("ruser"), captor.capture());
        assertThat(captor.getValue().category()).isEqualTo("Payroll");
        assertThat(captor.getValue().subject()).isEqualTo("Salary delay");
        assertThat(captor.getValue().description()).isEqualTo("Not credited");
        assertThat(captor.getValue().priority()).isEqualTo("HIGH");
    }

    @Test
    void detailUsesAuthenticatedUserAndId() throws Exception {
        when(service.grievance("ruser", "G1")).thenReturn(new MobileGrievanceDto.GrievanceRow(
                "G1", "Payroll", "Salary delay", "Not credited", "MEDIUM",
                "2", "Resolved", "Paid", "2026-12-29T08:18:59.098+0000", null));

        mockMvc.perform(get("/api/mobile/workspace/grievances/G1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("G1"))
                .andExpect(jsonPath("$.statusLabel").value("Resolved"))
                .andExpect(jsonPath("$.resolutionRemarks").value("Paid"));
    }

    @Test
    void errorsReturnProblemDetailWithExpectedStatus() throws Exception {
        when(service.grievances("ruser", "9"))
                .thenThrow(new InvalidFilterException("Status must be one of 0, 1, 2 or 3."));
        when(service.grievance("ruser", "G2"))
                .thenThrow(new ForbiddenException("You do not have access to this grievance."));
        when(service.grievance("ruser", "G3"))
                .thenThrow(new ResourceNotFoundException("Grievance not found."));

        mockMvc.perform(get("/api/mobile/workspace/grievances").param("status", "9"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Status must be one of 0, 1, 2 or 3."));
        mockMvc.perform(get("/api/mobile/workspace/grievances/G2"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("You do not have access to this grievance."));
        mockMvc.perform(get("/api/mobile/workspace/grievances/G3"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Grievance not found."));
    }
}
