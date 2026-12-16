package com.attendance.management.controller;

import com.attendance.management.dto.MobileActivityCatalogDto;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileActivityCatalogService;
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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileActivityCatalogController.class)
class MobileActivityCatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileActivityCatalogService catalogService;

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
    void categoriesUseAuthenticatedUserAndSearch() throws Exception {
        when(catalogService.categories("ruser", "farmer")).thenReturn(List.of(
                new MobileActivityCatalogDto.Category(
                        "LC0043", "LC0043", "Farmer Engagement", true, 43)));

        mockMvc.perform(get("/api/mobile/activities/categories")
                        .param("search", "farmer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("LC0043"))
                .andExpect(jsonPath("$[0].name").value("Farmer Engagement"));
    }

    @Test
    void itemsUseAuthenticatedUserAndCategory() throws Exception {
        when(catalogService.items("ruser", "LC0043", "meeting")).thenReturn(List.of(
                new MobileActivityCatalogDto.Item(
                        "LC0043", "LC0043", "LKP0518", "LKP0518",
                        "Farmer meeting", true, 518)));

        mockMvc.perform(get("/api/mobile/activities/categories/LC0043/items")
                        .param("search", "meeting"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("LKP0518"))
                .andExpect(jsonPath("$[0].name").value("Farmer meeting"));
    }
}