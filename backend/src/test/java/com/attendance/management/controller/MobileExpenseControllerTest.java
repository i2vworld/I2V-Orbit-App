package com.attendance.management.controller;

import com.attendance.management.dto.MobileExpenseDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileExpenseService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileExpenseController.class)
class MobileExpenseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileExpenseService service;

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
    void settingsUseAuthenticatedUser() throws Exception {
        when(service.settings("ruser"))
                .thenReturn(new MobileExpenseDto.Settings(7, 5, 3, 500));

        mockMvc.perform(get("/api/mobile/workspace/expenses/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.addWindowDays").value(7))
                .andExpect(jsonPath("$.editWindowDays").value(5))
                .andExpect(jsonPath("$.maxBillPhotos").value(3))
                .andExpect(jsonPath("$.billRequiredFrom").value(500));
    }

    @Test
    void detailReturnsItemsProofsActivityHistoryAndFlags() throws Exception {
        when(service.detail("ruser", "E1")).thenReturn(new MobileExpenseDto.Detail(
                "E1", "I00827", "Asha Rao", "Local Conveyance/Logistics +1", "300.0",
                "2026-12-30", "0", "Pending", "Legacy remarks", "I00775",
                List.of(new MobileExpenseDto.ExpenseItem(
                        "LKP0399", "Local Conveyance/Logistics", "EX1", "Bus", 100.0,
                        List.of("https://legacy.example/p1.jpg"))),
                List.of("https://legacy.example/p1.jpg"),
                new MobileExpenseDto.ActivityInfo(
                        "loc-1", "Seed Demo", "Seed Demo", "MAIZE", "BrandA",
                        "2025-11-29", "Village One", "2", "12", "Demo"),
                List.of(new MobileExpenseDto.ApprovalStep(
                        "0", "Pending", null, "2026-12-29T10:00:00.000+0000", "Submitted")),
                null, false, true, "2027-01-06"));

        mockMvc.perform(get("/api/mobile/workspace/expenses/E1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("E1"))
                .andExpect(jsonPath("$.employeeName").value("Asha Rao"))
                .andExpect(jsonPath("$.items[0].expenseType").value("Local Conveyance/Logistics"))
                .andExpect(jsonPath("$.items[0].amount").value(100.0))
                .andExpect(jsonPath("$.items[0].proofs[0]")
                        .value("https://legacy.example/p1.jpg"))
                .andExpect(jsonPath("$.proofs[0]").value("https://legacy.example/p1.jpg"))
                .andExpect(jsonPath("$.activity.crop").value("MAIZE"))
                .andExpect(jsonPath("$.activity.date").value("2025-11-29"))
                .andExpect(jsonPath("$.approvalHistory[0].statusLabel").value("Pending"))
                .andExpect(jsonPath("$.canApprove").value(false))
                .andExpect(jsonPath("$.canEdit").value(true))
                .andExpect(jsonPath("$.editWindowEndsOn").value("2027-01-06"));
    }

    @Test
    void submitAcceptsMultipartFieldsAndBillPhotos() throws Exception {
        String items = "[{\"expenseTypeId\":\"LKP0399\",\"expenseSubTypeId\":\"EX1\",\"amount\":\"100.00\"}]";
        when(service.submit(eq("ruser"), isNull(), eq(items), eq("2026-12-30"),
                eq("Team travel"), isNull(), isNull(), any(MultipartFile[].class)))
                .thenReturn(new MobileWorkspaceDto.MutationResult(
                        "E1", "Expense submitted successfully."));

        MockMultipartHttpServletRequestBuilder request =
                multipart("/api/mobile/workspace/expenses/submit");
        request.param("items", items);
        request.param("expenseDate", "2026-12-30");
        request.param("remarks", "Team travel");
        request.file(new MockMultipartFile(
                "billPhotos", "receipt.jpg", "image/jpeg", new byte[]{1, 2, 3}));

        mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("E1"))
                .andExpect(jsonPath("$.message").value("Expense submitted successfully."));

        verify(service).submit(eq("ruser"), isNull(), eq(items), eq("2026-12-30"),
                eq("Team travel"), isNull(), isNull(), any(MultipartFile[].class));
    }

    @Test
    void approveUsesAuthenticatedUserAndRemarks() throws Exception {
        when(service.approve("ruser", "E1", "Looks good"))
                .thenReturn(new MobileWorkspaceDto.MutationResult(
                        "E1", "Expense approved successfully."));

        mockMvc.perform(post("/api/mobile/workspace/expenses/E1/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Looks good\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("E1"))
                .andExpect(jsonPath("$.message").value("Expense approved successfully."));
    }

    @Test
    void rejectAllowsMissingRemarksBody() throws Exception {
        when(service.reject(eq("ruser"), eq("E1"), isNull()))
                .thenReturn(new MobileWorkspaceDto.MutationResult(
                        "E1", "Expense rejected successfully."));

        mockMvc.perform(post("/api/mobile/workspace/expenses/E1/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Expense rejected successfully."));
    }

    @Test
    void reviewForbiddenErrorReturnsProblemDetail() throws Exception {
        when(service.approve(eq("ruser"), eq("E2"), any()))
                .thenThrow(new ForbiddenException("Only the assigned supervisor can review this claim."));

        mockMvc.perform(post("/api/mobile/workspace/expenses/E2/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"ok\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail")
                        .value("Only the assigned supervisor can review this claim."));
    }

    @Test
    void proofStreamsStoredFileWithImageContentType() throws Exception {
        byte[] bytes = new byte[]{1, 2, 3};
        when(service.proof("ruser", "abc.jpg")).thenReturn(new ByteArrayResource(bytes));

        mockMvc.perform(get("/api/mobile/workspace/expenses/proofs/abc.jpg"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(content().bytes(bytes));
    }
}
