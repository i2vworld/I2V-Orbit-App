package com.attendance.management.controller;

import com.attendance.management.dto.MobileGrowersDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileGrowersService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileGrowersController.class)
class MobileGrowersControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileGrowersService service;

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
    void growersUseAuthenticatedUserSearchAndLimit() throws Exception {
        when(service.growers("ruser", "ravi", 10)).thenReturn(new MobileGrowersDto.GrowerPage(List.of(
                new MobileGrowersDto.GrowerRow(
                        "g1", "Ravi", "9998887776", "Village One",
                        "COTTON, MAIZE", "BrandA, BrandB", 2, "2026-08-05"))));

        mockMvc.perform(get("/api/mobile/growers")
                        .param("search", "ravi")
                        .param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("g1"))
                .andExpect(jsonPath("$.content[0].name").value("Ravi"))
                .andExpect(jsonPath("$.content[0].mobile").value("9998887776"))
                .andExpect(jsonPath("$.content[0].village").value("Village One"))
                .andExpect(jsonPath("$.content[0].crop").value("COTTON, MAIZE"))
                .andExpect(jsonPath("$.content[0].brand").value("BrandA, BrandB"))
                .andExpect(jsonPath("$.content[0].demoCount").value(2))
                .andExpect(jsonPath("$.content[0].lastDemoDate").value("2026-08-05"));

        verify(service).growers("ruser", "ravi", 10);
    }

    @Test
    void growersDefaultToLimit100AndAllowMissingSearch() throws Exception {
        when(service.growers("ruser", null, 100)).thenReturn(new MobileGrowersDto.GrowerPage(List.of()));

        mockMvc.perform(get("/api/mobile/growers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        verify(service).growers("ruser", null, 100);
    }

    @Test
    void forbiddenFeatureReturnsProblemDetail() throws Exception {
        when(service.growers("ruser", null, 100))
                .thenThrow(new ForbiddenException("The required feature is not enabled for this account."));

        mockMvc.perform(get("/api/mobile/growers"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").value("The required feature is not enabled for this account."));
    }
}
