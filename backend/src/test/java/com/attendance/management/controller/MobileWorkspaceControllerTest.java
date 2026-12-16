package com.attendance.management.controller;

import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileWorkspaceService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileWorkspaceController.class)
class MobileWorkspaceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileWorkspaceService workspaceService;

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
    void demoListUsesAuthenticatedUserAndSource() throws Exception {
        when(workspaceService.demos("ruser", "CP", "paddy")).thenReturn(
                new MobileWorkspaceDto.DemoPage(
                        "CP",
                        new MobileWorkspaceDto.DemoMetrics(1, 0, 0, 0),
                        List.of(new MobileWorkspaceDto.DemoRow(
                                "D1", "Farmer", "9999999999", "Paddy", "Brand",
                                "2026-12-14", "DemoInitiated", null, "1", "0.0", "ruser"))));

        mockMvc.perform(get("/api/mobile/workspace/demos")
                        .param("source", "CP")
                        .param("search", "paddy"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("CP"))
                .andExpect(jsonPath("$.metrics.demos").value(1))
                .andExpect(jsonPath("$.content[0].farmerName").value("Farmer"));
    }

    @Test
    void expenseOptionsUseAuthenticatedUser() throws Exception {
        when(workspaceService.expenseOptions("ruser")).thenReturn(List.of(
                new MobileWorkspaceDto.ExpenseTypeOption(
                        "LKP0402", "Stationary",
                        List.of(new MobileWorkspaceDto.ExpenseSubTypeOption("EX0001", "PENS")))));

        mockMvc.perform(get("/api/mobile/workspace/expenses/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("LKP0402"))
                .andExpect(jsonPath("$[0].name").value("Stationary"))
                .andExpect(jsonPath("$[0].subTypes[0].id").value("EX0001"));
    }

    @Test
    void expenseCreateAcceptsActivityLinkFields() throws Exception {
        when(workspaceService.createExpense(eq("ruser"), any()))
                .thenReturn(new MobileWorkspaceDto.MutationResult(
                        "E1", "Expense added for the activity successfully."));

        mockMvc.perform(post("/api/mobile/workspace/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"expenseType":"Stationary","expenseTypeId":"LKP0402","expenseSubTypeId":"EX0001","amount":"100","expenseDate":"2026-12-16","remarks":"","activityId":"A1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("E1"))
                .andExpect(jsonPath("$.message").value("Expense added for the activity successfully."));
    }

    @Test
    void activityCreateUsesAuthenticatedUser() throws Exception {
        when(workspaceService.createActivity(eq("ruser"), any()))
                .thenReturn(new MobileWorkspaceDto.MutationResult(
                        "A1", "Activity saved successfully."));

        mockMvc.perform(post("/api/mobile/workspace/activities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType":"Farmer meeting","farmerName":"Farmer"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("A1"))
                .andExpect(jsonPath("$.message").value("Activity saved successfully."));
    }
}