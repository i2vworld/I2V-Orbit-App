package com.attendance.management.service;

import com.attendance.management.dto.UserRowDto;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.projection.UserDirectoryProjection;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceScopeFilter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Admin user directory: one row per employee with first/last seen dates.
 *
 * The all-time aggregation scans the unindexed heap (~50 s cold), so the
 * result is cached for 30 minutes. Read-only: nothing is written.
 */
@Service
@Transactional(readOnly = true)
public class UserDirectoryService {

    private static final long CACHE_TTL_MILLIS = 30 * 60 * 1000L;

    private final AttendanceRepository repository;
    private final Object cacheLock = new Object();
    private List<UserRowDto> cachedUsers;
    private String cachedScope;
    private long cachedUsersExpiresAt;

    public UserDirectoryService(AttendanceRepository repository) {
        this.repository = repository;
    }

    public List<UserRowDto> getUsers() {
        WorkspaceScopeFilter.activateCurrent();
        String scope = WorkspaceAccessContext.current().cacheKey();
        synchronized (cacheLock) {
            long now = System.currentTimeMillis();
            if (cachedUsers != null
                    && scope.equals(cachedScope)
                    && now < cachedUsersExpiresAt) {
                return cachedUsers;
            }
            List<UserRowDto> loaded = loadUsers();
            cachedUsers = loaded;
            cachedScope = scope;
            cachedUsersExpiresAt = System.currentTimeMillis() + CACHE_TTL_MILLIS;
            return loaded;
        }
    }

    private List<UserRowDto> loadUsers() {
        List<UserDirectoryProjection> projections = repository.findUserDirectory();
        List<UserRowDto> users = new ArrayList<>();
        for (UserDirectoryProjection row : projections) {
            String userId = normalize(row.getUserId());
            if (userId == null) {
                continue;
            }
            users.add(new UserRowDto(
                    userId,
                    display(row.getEmployeeName(), userId),
                    normalize(row.getCountryName()),
                    normalize(row.getUnitName()),
                    normalize(row.getSquadName()),
                    parseDate(row.getFirstDate()),
                    parseDate(row.getLastDate()),
                    row.getRecordCount() == null ? 0 : row.getRecordCount()));
        }
        users.sort(Comparator.comparing(UserRowDto::userId, String.CASE_INSENSITIVE_ORDER));
        return users;
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String display(String value, String fallback) {
        String normalized = normalize(value);
        return normalized == null ? fallback : normalized;
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}
