package com.attendance.management.service;

import com.attendance.management.dto.AttendanceUserRoleDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read-only role lookup for attendance rows, sourced from UserDetails.RoleName. */
@Service
@Transactional(readOnly = true)
public class AttendanceUserRoleService {

    private final JdbcTemplate jdbc;

    public AttendanceUserRoleService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<AttendanceUserRoleDto> getRoles() {
        return jdbc.query("""
                SELECT UserName, RoleName
                FROM dbo.UserDetails
                WHERE UserName IS NOT NULL AND LTRIM(RTRIM(UserName)) <> ''
                """, (result, rowNum) -> new AttendanceUserRoleDto(
                result.getString("UserName") == null ? null : result.getString("UserName").trim(),
                result.getString("RoleName") == null || result.getString("RoleName").isBlank()
                        ? null
                        : result.getString("RoleName").trim()));
    }
}
