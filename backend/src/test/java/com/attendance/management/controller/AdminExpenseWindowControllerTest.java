package com.attendance.management.controller;

import com.attendance.management.dto.ExpenseWindowDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.ExpenseWindowSettingsService;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminExpenseWindowController.class)
class AdminExpenseWindowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ExpenseWindowSettingsService service;

    @BeforeEach
    void authenticate() {
        WorkspaceAccess access = WorkspaceAccess.admin("Admin");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "token", List.of()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getReturnsConfiguredWindowForAuthenticatedAdmin() throws Exception {
        when(service.adminSettings("admin"))
                .thenReturn(new ExpenseWindowDto.Settings(7, 7));

        mockMvc.perform(get("/api/admin/expense-window"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.addWindowDays").value(7))
                .andExpect(jsonPath("$.editWindowDays").value(7));
    }

    @Test
    void putPersistsAndReturnsSavedWindow() throws Exception {
        when(service.update(eq("admin"), any()))
                .thenReturn(new ExpenseWindowDto.Settings(10, 4));

        mockMvc.perform(put("/api/admin/expense-window")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addWindowDays\":10,\"editWindowDays\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.addWindowDays").value(10))
                .andExpect(jsonPath("$.editWindowDays").value(4));

        ArgumentCaptor<ExpenseWindowDto.UpdateRequest> captor =
                ArgumentCaptor.forClass(ExpenseWindowDto.UpdateRequest.class);
        verify(service).update(eq("admin"), captor.capture());
        assertThat(captor.getValue().addWindowDays()).isEqualTo(10);
        assertThat(captor.getValue().editWindowDays()).isEqualTo(4);
    }

    @Test
    void invalidWindowReturnsProblemDetail() throws Exception {
        doThrow(new InvalidFilterException("Add window days must be between 0 and 365."))
                .when(service).update(eq("admin"), any());

        mockMvc.perform(put("/api/admin/expense-window")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"addWindowDays\":-1,\"editWindowDays\":7}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"))
                .andExpect(jsonPath("$.detail").value("Add window days must be between 0 and 365."));
    }
}
