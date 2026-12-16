package com.attendance.management.controller;

import com.attendance.management.dto.RolePermissionsDto;
import com.attendance.management.dto.TenantDto;
import com.attendance.management.dto.UserPermissionsAuditDto;
import com.attendance.management.service.RbacService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminRbacController.class)
class AdminRbacControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RbacService rbacService;

    @Test
    void tenantsAreExposedForTheFeatureTenantSelector() throws Exception {
        when(rbacService.tenants()).thenReturn(List.of(
                new TenantDto("T1", "TE000001", "DIBBLE TECH PVT LTD"),
                new TenantDto("T2", "TE000002", "DIBBLE AGRI")));

        mockMvc.perform(get("/api/admin/tenants"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].tenantId").value("TE000001"));
    }

    @Test
    void roleFeaturesReturnRoleCountsAndModules() throws Exception {
        when(rbacService.rolePermissions("RL000002", "mobile", "MO0001"))
                .thenReturn(new RolePermissionsDto(
                        "RL000002", "Field Officer", "TE000001", "DIBBLE TECH PVT LTD",
                        true, 2, 98, 96, List.of()));

        mockMvc.perform(get("/api/admin/roles/RL000002/features")
                        .param("search", "mobile")
                        .param("moduleId", "MO0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleName").value("Field Officer"))
                .andExpect(jsonPath("$.grantedCount").value(2))
                .andExpect(jsonPath("$.totalFeatures").value(98))
                .andExpect(jsonPath("$.modules").isArray());
    }

    @Test
    void saveRoleFeaturesDelegatesTheSelectedFeatureIds() throws Exception {
        when(rbacService.saveRolePermissions(eq("RL000002"), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new RolePermissionsDto(
                        "RL000002", "Field Officer", "TE000001", "DIBBLE TECH PVT LTD",
                        true, 1, 98, 96, List.of()));

        mockMvc.perform(put("/api/admin/roles/RL000002/features")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"featureIds":["FT0027"],"moduleId":"MO0001"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grantedCount").value(1));

        verify(rbacService).saveRolePermissions(
                eq("RL000002"), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void userFeatureAuditIsExposed() throws Exception {
        when(rbacService.userPermissions("ruser")).thenReturn(new UserPermissionsAuditDto(
                "U1", "ruser", "Ravi User", "RL000001", "Field Officer",
                "TE000001", "TENANT ONE", true, true, false,
                2, 2, List.of(), List.of(), List.of()));

        mockMvc.perform(get("/api/admin/users/ruser/features"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ruser"))
                .andExpect(jsonPath("$.roleGrantedCount").value(2))
                .andExpect(jsonPath("$.effectiveCount").value(2));
    }
}
