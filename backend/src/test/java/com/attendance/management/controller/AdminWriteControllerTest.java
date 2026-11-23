package com.attendance.management.controller;

import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.service.AdminWriteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminWriteController.class)
class AdminWriteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminWriteService adminWriteService;

    @Test
    void creatingABrandDelegatesToTheService() throws Exception {
        mockMvc.perform(post("/api/admin/brands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Acerbo","category":"FUNGICIDES",
                                 "segment":"PESTICIDES","active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        verify(adminWriteService).saveBrand(isNull(), any());
    }

    @Test
    void updatingABrandUsesTheRowId() throws Exception {
        mockMvc.perform(put("/api/admin/brands/abc-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Acerbo","category":"FUNGICIDES",
                                 "segment":"PESTICIDES","active":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        verify(adminWriteService).saveBrand(eq("abc-1"), any());
    }

    @Test
    void geoRowsAreSavedForTheRequestedLevel() throws Exception {
        mockMvc.perform(post("/api/admin/geo/units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"parent":"INDIA","name":"WEST 3","code":"WT3","active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        verify(adminWriteService).saveGeo(eq("units"), isNull(), any());
    }

    @Test
    void validationProblemsReturnProblemDetail() throws Exception {
        doThrow(new InvalidFilterException("Please enter Brand Name"))
                .when(adminWriteService).saveBrand(isNull(), any());

        mockMvc.perform(post("/api/admin/brands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","category":"","segment":"","active":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"));
    }

    @Test
    void creatingAUserDelegatesToTheService() throws Exception {
        mockMvc.perform(post("/api/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userName":"1WZ999","firstName":"Test","lastName":"User",
                                 "mobile":"9000000000","role":"Field Officer","version":"2.1.4",
                                 "doj":"2026-01-01","resignDate":"","greytHR":"999",
                                 "password":"Test@123","active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        verify(adminWriteService).saveUser(isNull(), any());
    }

    @Test
    void creatingARoleDelegatesToTheService() throws Exception {
        mockMvc.perform(post("/api/admin/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"QA Role","geoLevel":"FOT","active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        verify(adminWriteService).saveRole(isNull(), any());
    }

    @Test
    void resettingAPasswordDelegatesToTheService() throws Exception {
        mockMvc.perform(put("/api/admin/users/u1/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"NewSecret@1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        verify(adminWriteService).resetPassword(eq("u1"), eq("NewSecret@1"));
    }

    @Test
    void emptyPasswordReturnsProblemDetail() throws Exception {
        doThrow(new InvalidFilterException("Please enter Password"))
                .when(adminWriteService).resetPassword(eq("u1"), any());

        mockMvc.perform(put("/api/admin/users/u1/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"));
    }

    @Test
    void browserPreflightAllowsAdminPutRequestsFromLocalFrontend() throws Exception {
        mockMvc.perform(options("/api/admin/users/u1/password")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "PUT")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string(
                        "Access-Control-Allow-Methods",
                        org.hamcrest.Matchers.containsString("PUT")));
    }
}
