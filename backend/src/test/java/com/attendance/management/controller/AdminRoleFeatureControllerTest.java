package com.attendance.management.controller;

import com.attendance.management.dto.AdminRoleFeatureDtos.Catalog;
import com.attendance.management.dto.AdminRoleFeatureDtos.FeatureModule;
import com.attendance.management.dto.AdminRoleFeatureDtos.FeatureOption;
import com.attendance.management.dto.AdminRoleFeatureDtos.RoleOption;
import com.attendance.management.dto.AdminRoleFeatureDtos.RoleState;
import com.attendance.management.dto.AdminRoleFeatureDtos.SaveRequest;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.RoleFeatureService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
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

@WebMvcTest(AdminRoleFeatureController.class)
class AdminRoleFeatureControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoleFeatureService roleFeatureService;

    @Test
    void catalogReturnsRolesAndGroupedFeatures() throws Exception {
        when(roleFeatureService.catalog()).thenReturn(new Catalog(
                List.of(new RoleOption("RL000027", "Hrmanager", 2)),
                List.of(new FeatureModule("MO0008", "FieldForce", List.of(
                        new FeatureOption("FT0012", "MO0008", "FieldForce",
                                "FieldForce", "FIELDFORCE", true))))));

        mockMvc.perform(get("/api/admin/role-features"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0].roleId").value("RL000027"))
                .andExpect(jsonPath("$.roles[0].roleName").value("Hrmanager"))
                .andExpect(jsonPath("$.modules[0].features[0].aliasFeatureId").value("FIELDFORCE"));
    }

    @Test
    void roleStateReturnsActiveFeatureIds() throws Exception {
        when(roleFeatureService.roleState("RL000027")).thenReturn(
                new RoleState("RL000027", "Hrmanager", List.of("FT0012", "FT0085")));

        mockMvc.perform(get("/api/admin/role-features/RL000027"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roleId").value("RL000027"))
                .andExpect(jsonPath("$.activeFeatureIds[0]").value("FT0012"))
                .andExpect(jsonPath("$.activeFeatureIds[1]").value("FT0085"));
    }

    @Test
    void savingPermissionsUsesSignedInAdminAndReturnsState() throws Exception {
        when(roleFeatureService.save(eq("RL000027"), eq(new SaveRequest(List.of("FT0012", "FT0085"))), eq("admin")))
                .thenReturn(new RoleState("RL000027", "Hrmanager", List.of("FT0012", "FT0085")));
        WorkspaceAccess access = WorkspaceAccess.admin("admin");
        var authentication = new UsernamePasswordAuthenticationToken(access, "test-token");

        mockMvc.perform(put("/api/admin/role-features/RL000027")
                        .principal(authentication)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activeFeatureIds":["FT0012","FT0085"]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeFeatureIds.length()").value(2));

        verify(roleFeatureService).save(eq("RL000027"),
                eq(new SaveRequest(List.of("FT0012", "FT0085"))), eq("admin"));
    }
}
