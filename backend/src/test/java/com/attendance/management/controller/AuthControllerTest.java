package com.attendance.management.controller;

import com.attendance.management.dto.LoginUserDto;
import com.attendance.management.dto.UserProfileDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.AuthenticationService;
import org.junit.jupiter.api.AfterEach;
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

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void successfulDatabaseLoginReturnsOnlySafeUserProfileFields() throws Exception {
        when(authenticationService.login(any())).thenReturn(
                new LoginUserDto(
                        "user-id", "Admin", "Admin I", "Admin", "signed-token", "Bearer", 1_800_000_000_000L));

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
                        "mobile-token", "Bearer", 1_800_000_000_000L));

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

    @Test
    void authenticatedProfileReturnsTheCurrentEmployee() throws Exception {
        WorkspaceAccess access = WorkspaceAccess.admin("admin");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "token", List.of()));
        when(authenticationService.profile("admin"))
                .thenReturn(new UserProfileDto("user-id", "Admin", "Admin I", "Admin"));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("user-id"))
                .andExpect(jsonPath("$.username").value("Admin"))
                .andExpect(jsonPath("$.displayName").value("Admin I"))
                .andExpect(jsonPath("$.role").value("Admin"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }
}
