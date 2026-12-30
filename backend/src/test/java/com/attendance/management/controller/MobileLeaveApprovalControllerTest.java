package com.attendance.management.controller;

import com.attendance.management.dto.MobileLeaveApprovalDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileLeaveApprovalService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileLeaveApprovalController.class)
class MobileLeaveApprovalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileLeaveApprovalService service;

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
    void approvalsListUsesAuthenticatedUser() throws Exception {
        when(service.approvals("ruser")).thenReturn(new MobileLeaveApprovalDto.ApprovalPage(List.of(
                new MobileLeaveApprovalDto.ApprovalRow(
                        "L1", "emp", "Emp Loyee", "Field Officer", "2026-12-24", "2026-12-24",
                        "Casual Leave", "0", "Pending", "Need leave",
                        "2026-12-18T10:00:00.000+0000"))));

        mockMvc.perform(get("/api/mobile/workspace/leaves/approvals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("L1"))
                .andExpect(jsonPath("$.content[0].userName").value("emp"))
                .andExpect(jsonPath("$.content[0].employeeName").value("Emp Loyee"))
                .andExpect(jsonPath("$.content[0].roleName").value("Field Officer"))
                .andExpect(jsonPath("$.content[0].fromDate").value("2026-12-24"))
                .andExpect(jsonPath("$.content[0].toDate").value("2026-12-24"))
                .andExpect(jsonPath("$.content[0].purpose").value("Casual Leave"))
                .andExpect(jsonPath("$.content[0].status").value("0"))
                .andExpect(jsonPath("$.content[0].statusLabel").value("Pending"))
                .andExpect(jsonPath("$.content[0].remarks").value("Need leave"))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-12-18T10:00:00.000+0000"));

        verify(service).approvals("ruser");
    }

    @Test
    void approveUsesAuthenticatedUserAndRemarks() throws Exception {
        when(service.approve("ruser", "L1", "Looks good"))
                .thenReturn(new MobileWorkspaceDto.MutationResult("L1", "Leave approved successfully."));

        mockMvc.perform(post("/api/mobile/workspace/leaves/L1/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Looks good\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("L1"))
                .andExpect(jsonPath("$.message").value("Leave approved successfully."));

        verify(service).approve("ruser", "L1", "Looks good");
    }

    @Test
    void rejectAcceptsEmptyBodyAsMissingRemarks() throws Exception {
        when(service.reject(eq("ruser"), eq("L2"), isNull()))
                .thenReturn(new MobileWorkspaceDto.MutationResult("L2", "Leave rejected successfully."));

        mockMvc.perform(post("/api/mobile/workspace/leaves/L2/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("L2"))
                .andExpect(jsonPath("$.message").value("Leave rejected successfully."));

        verify(service).reject(eq("ruser"), eq("L2"), isNull());
    }

    @Test
    void nonPendingLeaveReturnsProblemDetail() throws Exception {
        when(service.approve(eq("ruser"), eq("L3"), any()))
                .thenThrow(new InvalidFilterException("Only pending leave requests can be reviewed."));

        mockMvc.perform(post("/api/mobile/workspace/leaves/L3/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"))
                .andExpect(jsonPath("$.detail").value("Only pending leave requests can be reviewed."));
    }
}
