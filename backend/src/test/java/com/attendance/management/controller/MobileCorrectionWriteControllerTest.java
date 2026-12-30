package com.attendance.management.controller;

import com.attendance.management.dto.MobileCorrectionDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileCorrectionWriteService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileCorrectionWriteController.class)
class MobileCorrectionWriteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileCorrectionWriteService service;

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
    void submitUsesAuthenticatedUserDateAndProblem() throws Exception {
        when(service.submit(eq("ruser"), any())).thenReturn(new MobileWorkspaceDto.MutationResult(
                "T1", "Attendance correction request submitted successfully."));

        mockMvc.perform(post("/api/mobile/attendance/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"2026-12-28\",\"problem\":\"Missed punch\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("T1"))
                .andExpect(jsonPath("$.message")
                        .value("Attendance correction request submitted successfully."));

        ArgumentCaptor<MobileCorrectionDto.CreateRequest> captor =
                ArgumentCaptor.forClass(MobileCorrectionDto.CreateRequest.class);
        verify(service).submit(eq("ruser"), captor.capture());
        assertThat(captor.getValue().date()).isEqualTo("2026-12-28");
        assertThat(captor.getValue().problem()).isEqualTo("Missed punch");
    }

    @Test
    void missingBodyIsPassedAsNullRequest() throws Exception {
        when(service.submit(eq("ruser"), eq(null))).thenReturn(new MobileWorkspaceDto.MutationResult(
                "T1", "Attendance correction request submitted successfully."));

        mockMvc.perform(post("/api/mobile/attendance/corrections")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(service).submit("ruser", null);
    }

    @Test
    void readOnlyFeatureReturnsProblemDetail() throws Exception {
        when(service.submit(eq("ruser"), any()))
                .thenThrow(new ForbiddenException("This feature is read-only for this account."));

        mockMvc.perform(post("/api/mobile/attendance/corrections")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"2026-12-28\",\"problem\":\"Missed punch\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").value("This feature is read-only for this account."));
    }
}
