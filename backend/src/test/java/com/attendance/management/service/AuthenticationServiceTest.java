package com.attendance.management.service;

import com.attendance.management.dto.LoginRequest;
import com.attendance.management.dto.LoginUserDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;

import java.sql.ResultSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthenticationServiceTest {

    private static final String SECRET =
            "test-only-jwt-signing-key-with-more-than-32-bytes";

    @Test
    void activeAdminUserCanSignIn() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ResultSet row = mock(ResultSet.class);
        when(row.next()).thenReturn(true);
        when(row.getString("_id")).thenReturn("user-1");
        when(row.getString("UserName")).thenReturn("I00387");
        when(row.getString("FirstName")).thenReturn("Test");
        when(row.getString("LastName")).thenReturn("User");
        when(row.getString("RoleName")).thenReturn("Admin");
        when(row.getString("IsActive")).thenReturn("1");
        when(row.getString("Password")).thenReturn("correct-password");

        when(jdbc.query(anyString(), any(ResultSetExtractor.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    ResultSetExtractor<?> extractor = invocation.getArgument(1);
                    return extractor.extractData(row);
                });

        JwtService jwtService = new JwtService(new ObjectMapper(), SECRET, 3_600_000L, true);
        AuthenticationService service = new AuthenticationService(jdbc, jwtService);

        LoginUserDto result = service.login(new LoginRequest("I00387", "correct-password"));

        assertThat(result.username()).isEqualTo("I00387");
        assertThat(result.role()).isEqualTo("Admin");
        assertThat(result.accessToken()).isNotBlank();
    }

    @Test
    void activeNonAdminUserCanSignIn() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ResultSet row = mock(ResultSet.class);
        when(row.next()).thenReturn(true);
        when(row.getString("_id")).thenReturn("user-1");
        when(row.getString("UserName")).thenReturn("I00387");
        when(row.getString("FirstName")).thenReturn("Test");
        when(row.getString("LastName")).thenReturn("Employee");
        when(row.getString("RoleName")).thenReturn("Head Office");
        when(row.getString("IsActive")).thenReturn("1");
        when(row.getString("Password")).thenReturn("correct-password");

        when(jdbc.query(anyString(), any(ResultSetExtractor.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    ResultSetExtractor<?> extractor = invocation.getArgument(1);
                    return extractor.extractData(row);
                });

        JwtService jwtService = new JwtService(new ObjectMapper(), SECRET, 3_600_000L, true);
        AuthenticationService service = new AuthenticationService(jdbc, jwtService);

        LoginUserDto result = service.login(new LoginRequest("I00387", "correct-password"));

        assertThat(result.username()).isEqualTo("I00387");
        assertThat(result.displayName()).isEqualTo("Test Employee");
        assertThat(result.role()).isEqualTo("Head Office");
        assertThat(result.accessToken()).isNotBlank();
    }

    @Test
    void inactiveUserIsRejected() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ResultSet row = mock(ResultSet.class);
        when(row.next()).thenReturn(true);
        when(row.getString("_id")).thenReturn("user-1");
        when(row.getString("UserName")).thenReturn("I00387");
        when(row.getString("RoleName")).thenReturn("Field Officer");
        when(row.getString("IsActive")).thenReturn("0");
        when(row.getString("Password")).thenReturn("correct-password");

        when(jdbc.query(anyString(), any(ResultSetExtractor.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    ResultSetExtractor<?> extractor = invocation.getArgument(1);
                    return extractor.extractData(row);
                });

        JwtService jwtService = new JwtService(new ObjectMapper(), SECRET, 3_600_000L, true);
        AuthenticationService service = new AuthenticationService(jdbc, jwtService);

        assertThatThrownBy(() -> service.login(new LoginRequest("I00387", "correct-password")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        ResultSet row = mock(ResultSet.class);
        when(row.next()).thenReturn(true);
        when(row.getString("_id")).thenReturn("user-1");
        when(row.getString("UserName")).thenReturn("I00387");
        when(row.getString("RoleName")).thenReturn("Head Office");
        when(row.getString("IsActive")).thenReturn("1");
        when(row.getString("Password")).thenReturn("correct-password");

        when(jdbc.query(anyString(), any(ResultSetExtractor.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    ResultSetExtractor<?> extractor = invocation.getArgument(1);
                    return extractor.extractData(row);
                });

        JwtService jwtService = new JwtService(new ObjectMapper(), SECRET, 3_600_000L, true);
        AuthenticationService service = new AuthenticationService(jdbc, jwtService);

        assertThatThrownBy(() -> service.login(new LoginRequest("I00387", "wrong-password")))
                .isInstanceOf(InvalidCredentialsException.class);
    }
}
