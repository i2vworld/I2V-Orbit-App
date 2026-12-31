package com.attendance.management.controller;

import com.attendance.management.dto.BrandDto;
import com.attendance.management.dto.CatalogRowDto;
import com.attendance.management.dto.RoleDto;
import com.attendance.management.service.AdminCatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminCatalogController.class)
class AdminCatalogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminCatalogService adminCatalogService;

    @Test
    void brandsReturnTheMappedRows() throws Exception {
        when(adminCatalogService.brands())
                .thenReturn(List.of(
                        new BrandDto("b1", "Acerbo", "FUNGICIDES", "PESTICIDES", true),
                        new BrandDto("b2", "Admire", "INSECTICIDES", "PESTICIDES", false)));

        mockMvc.perform(get("/api/admin/brands"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Acerbo"))
                .andExpect(jsonPath("$[0].category").value("FUNGICIDES"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].active").value(false));
    }

    @Test
    void productCategoriesReturnTheActiveMasterNames() throws Exception {
        when(adminCatalogService.productCategories())
                .thenReturn(List.of("HERBICIDES", "INSECTICIDES", "SEED TREATMENT"));

        mockMvc.perform(get("/api/admin/product-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0]").value("HERBICIDES"))
                .andExpect(jsonPath("$[2]").value("SEED TREATMENT"));
    }

    @Test
    void geoReturnsRowsForTheRequestedLevel() throws Exception {
        when(adminCatalogService.geo("units"))
                .thenReturn(List.of(new CatalogRowDto("L2001", "INDIA", "WEST 1", "WT1", true)));

        mockMvc.perform(get("/api/admin/geo").param("level", "units"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("WEST 1"))
                .andExpect(jsonPath("$[0].parent").value("INDIA"))
                .andExpect(jsonPath("$[0].code").value("WT1"));
    }

    @Test
    void unknownGeoLevelReturnsProblemDetail() throws Exception {
        when(adminCatalogService.geo("countries"))
                .thenThrow(new com.attendance.management.exception.InvalidFilterException(
                        "Unknown geo level 'countries'. Use units, squads, territories or fots."));

        mockMvc.perform(get("/api/admin/geo").param("level", "countries"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"));
    }

    @Test
    void missingGeoLevelIsRejected() throws Exception {
        mockMvc.perform(get("/api/admin/geo"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void usersReturnTheRealDirectoryRows() throws Exception {
        when(adminCatalogService.adminUsers())
                .thenReturn(List.of(new com.attendance.management.dto.AdminUserDto(
                        "u1", "I00606", "Basavaraj", "I", "9902751756",
                        "Field Officer", "2.0.8", "01-08-2025", null, "606",
                        true, "WEST 1", "SOLAPUR", "Solapur", "MOHOL", "Bayer")));

        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userName").value("I00606"))
                .andExpect(jsonPath("$[0].lastName").value("I"))
                .andExpect(jsonPath("$[0].mobile").value("9902751756"))
                .andExpect(jsonPath("$[0].version").value("2.0.8"))
                .andExpect(jsonPath("$[0].doj").value("01-08-2025"))
                .andExpect(jsonPath("$[0].greytHR").value("606"))
                .andExpect(jsonPath("$[0].password").value("Bayer"))
                .andExpect(jsonPath("$[0].active").value(true));
    }

    @Test
    void userRolesReturnOnlyUsernameAndRole() throws Exception {
        when(adminCatalogService.userRoles())
                .thenReturn(List.of(new com.attendance.management.dto.UserRoleDto(
                        "I00387", "Head Office")));

        mockMvc.perform(get("/api/admin/user-roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value("I00387"))
                .andExpect(jsonPath("$[0].roleName").value("Head Office"))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    @Test
    void rolesCanBeFilteredToActiveOnlyAndFetchedIndividually() throws Exception {
        RoleDto role = new RoleDto("r1", "RL000020", "Head Office", "COUNTRY",
                true, 12, "TE000001", "DIBBLE TECH PVT LTD");
        when(adminCatalogService.roles(true)).thenReturn(List.of(role));
        when(adminCatalogService.role("RL000020")).thenReturn(role);

        mockMvc.perform(get("/api/admin/roles").param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].roleId").value("RL000020"))
                .andExpect(jsonPath("$[0].active").value(true));

        mockMvc.perform(get("/api/admin/roles/RL000020"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Head Office"));
    }

    @Test
    void moduleAndFeatureFiltersUseTheBackendQueryParameters() throws Exception {
        when(adminCatalogService.modules("Mobile", "TE000001"))
                .thenReturn(List.of(new CatalogRowDto(
                        "m1", null, "Mobile", "MO0001", true,
                        null, null, null, "TE000001", "DIBBLE TECH PVT LTD", null, null)));
        when(adminCatalogService.features("attendance", "TE000001", "MO0001"))
                .thenReturn(List.of(new CatalogRowDto(
                        "f1", "Mobile", "Attendance", "ATTENDANCE", true,
                        null, null, null, "TE000001", "DIBBLE TECH PVT LTD", null, null)));

        mockMvc.perform(get("/api/admin/modules")
                        .param("search", "Mobile")
                        .param("tenantId", "TE000001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("MO0001"));

        mockMvc.perform(get("/api/admin/features")
                        .param("search", "attendance")
                        .param("tenantId", "TE000001")
                        .param("moduleId", "MO0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("ATTENDANCE"));
    }

    @Test
    void lookupCategoriesReturnTheMappedRows() throws Exception {
        when(adminCatalogService.lookupCategories())
                .thenReturn(List.of(new CatalogRowDto("lc1", null, "SupplierType", "LC0002", true)));

        mockMvc.perform(get("/api/admin/lookup-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("SupplierType"))
                .andExpect(jsonPath("$[0].code").value("LC0002"));
    }
}
