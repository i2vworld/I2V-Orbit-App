package com.attendance.management.controller;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileFeatureCatalogDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.dto.RbacModuleDto;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.RbacService;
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

@WebMvcTest(MobileRbacController.class)
class MobileRbacControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RbacService rbacService;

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
    void permissionsReturnTheAuthenticatedUsersEffectiveFeatures() throws Exception {
        when(rbacService.effectivePermissions("ruser")).thenReturn(
                new EffectivePermissionsDto(
                        "U1", "ruser", "Ravi User", "RL000001", "Field Officer",
                        "TE000001", "TENANT ONE", true, false, 1, 3,
                        List.of(new RbacFeatureDto(
                                "F1", "FT0001", "ATTENDANCE", "Attendance",
                                "MO0001", "Mobile", true, true, false, "ROLE"))));

        mockMvc.perform(get("/api/mobile/permissions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ruser"))
                .andExpect(jsonPath("$.roleName").value("Field Officer"))
                .andExpect(jsonPath("$.tenantId").value("TE000001"))
                .andExpect(jsonPath("$.grantedCount").value(1))
                .andExpect(jsonPath("$.permissions[0].featureId").value("FT0001"))
                .andExpect(jsonPath("$.permissions[0].source").value("ROLE"));
    }

    @Test
    void featureCatalogSupportsSearchAndModuleFilters() throws Exception {
        when(rbacService.featureCatalog("ruser", "attend", "MO0001")).thenReturn(
                new MobileFeatureCatalogDto(
                        "ruser", "RL000001", "Field Officer",
                        "TE000001", "TENANT ONE", true, 1, 3,
                        List.of(new RbacModuleDto(
                                "M1", "MO0001", "Mobile", true, 1, 2, 2,
                                List.of(new RbacFeatureDto(
                                        "F1", "FT0001", "ATTENDANCE", "Attendance",
                                        "MO0001", "Mobile", true, true, false, "ROLE"))))));

        mockMvc.perform(get("/api/mobile/features")
                        .param("search", "attend")
                        .param("moduleId", "MO0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grantedCount").value(1))
                .andExpect(jsonPath("$.modules[0].moduleId").value("MO0001"))
                .andExpect(jsonPath("$.modules[0].features[0].featureName").value("Attendance"));
    }
}
