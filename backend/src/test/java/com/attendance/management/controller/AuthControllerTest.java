package com.attendance.management.controller;

import com.attendance.management.dto.LoginUserDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.service.AuthenticationService;
import com.attendance.management.service.EmployeeAvatarService;
import com.attendance.management.service.RoleFeatureService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private EmployeeAvatarService employeeAvatarService;

    @MockitoBean
    private RoleFeatureService roleFeatureService;

    @Test
    void successfulDatabaseLoginReturnsOnlySafeUserProfileFields() throws Exception {
        when(authenticationService.login(any())).thenReturn(
                new LoginUserDto(
                        "user-id", "Admin", "Admin I", "Admin", "signed-token", "Bearer", 1_800_000_000_000L, null));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"Admin","password":"database-secret"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-id"))
                .andExpect(jsonPath("$.username").value("Admin"))
                .andExpect(jsonPath("$.displayName").value("Admin I"))
                .andExpect(jsonPath("$.role").value("Admin"))
                .andExpect(jsonPath("$.accessToken").value("signed-token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void currentUserFeaturesAreReturnedSorted() throws Exception {
        when(roleFeatureService.activeFeatureAliases("hrm_test"))
                .thenReturn(new java.util.LinkedHashSet<>(java.util.List.of("HOME", "FIELDFORCE", "EXCELDOWNLOAD")));
        var access = com.attendance.management.security.WorkspaceAccess.employee("HRM_test");
        var authentication = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                access, "test-token");

        mockMvc.perform(get("/api/auth/features").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("EXCELDOWNLOAD"))
                .andExpect(jsonPath("$[1]").value("FIELDFORCE"))
                .andExpect(jsonPath("$[2]").value("HOME"));
    }

    @Test
    void invalidCredentialsReturnUnauthorized() throws Exception {
        doThrow(new InvalidCredentialsException())
                .when(authenticationService).login(any());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"Admin","password":"wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password."));
    }

    @Test
    void mobileLoginReturnsTheActiveEmployeeRole() throws Exception {
        when(authenticationService.loginMobile(any())).thenReturn(
                new LoginUserDto(
                        "user-2", "I00412", "Field Officer", "Field Officer",
                        "mobile-token", "Bearer", 1_800_000_000_000L, null));

        mockMvc.perform(post("/api/auth/mobile/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"I00412","password":"database-secret"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-2"))
                .andExpect(jsonPath("$.username").value("I00412"))
                .andExpect(jsonPath("$.role").value("Field Officer"))
                .andExpect(jsonPath("$.accessToken").value("mobile-token"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void mobileLoginInvalidCredentialsReturnUnauthorized() throws Exception {
        doThrow(new InvalidCredentialsException())
                .when(authenticationService).loginMobile(any());

        mockMvc.perform(post("/api/auth/mobile/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"I00412","password":"wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password."));
    }
}
