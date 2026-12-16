package com.attendance.management.service;

import com.attendance.management.dto.MobileFarmerMeetingDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Resolves the FOT values assigned to an authenticated user.
 *
 * <p>{@code dbo.UserAccessControlMapping.SalesArea} is the authoritative
 * user-to-sales-area assignment. {@code dbo.UserDetails} contains employee
 * master data and is not used as a fallback: a missing assignment must be
 * surfaced instead of silently granting access to a different FOT.</p>
 *
 * <p>The current Farmer Meeting screen treats L4 (the existing territory
 * level) as FOT. The assignment is joined to active L4 master rows within the
 * authenticated tenant.</p>
 */
@Service
public class MobileFotAssignmentService {

    private final JdbcTemplate jdbc;

    public MobileFotAssignmentService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<MobileFarmerMeetingDto.FotOption> assignedFots(String username, String tenantId) {
        String normalizedUsername = username == null ? "" : username.trim();
        String normalizedTenant = tenantId == null ? "" : tenantId.trim();
        if (normalizedUsername.isEmpty() || normalizedTenant.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT DISTINCT l4.L4Id, l4.L4Name,
                                l4.L1Id, l4.L1Name, l4.L2Id, l4.L2Name,
                                l4.L3Id, l4.L3Name
                FROM dbo.UserAccessControlMapping uacm
                CROSS APPLY OPENJSON(CASE WHEN ISJSON(uacm.SalesArea) = 1 THEN uacm.SalesArea ELSE '[]' END)
                    WITH (L4 nvarchar(50) '$.L4') area
                JOIN dbo.L4 l4 ON l4.L4Id = area.L4
                WHERE uacm.IsActive = '1'
                  AND LOWER(LTRIM(RTRIM(uacm.UserName))) = LOWER(?)
                  AND l4.IsActive = '1'
                  AND l4.TenantId = ?
                ORDER BY l4.L4Name
                """, (rs, rowNum) -> new MobileFarmerMeetingDto.FotOption(
                text(rs.getString("L4Id")), text(rs.getString("L4Name")),
                text(rs.getString("L1Id")), text(rs.getString("L1Name")),
                text(rs.getString("L2Id")), text(rs.getString("L2Name")),
                text(rs.getString("L3Id")), text(rs.getString("L3Name")),
                text(rs.getString("L4Id")), text(rs.getString("L4Name"))),
                normalizedUsername, normalizedTenant);
    }

    @Transactional(readOnly = true)
    public boolean isAssigned(String username, String tenantId, String fotId) {
        String normalizedFot = fotId == null ? "" : fotId.trim();
        if (normalizedFot.isEmpty()) {
            return false;
        }
        return assignedFots(username, tenantId).stream()
                .anyMatch(fot -> fot.id().toUpperCase(Locale.ROOT)
                        .equals(normalizedFot.toUpperCase(Locale.ROOT)));
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }
}
