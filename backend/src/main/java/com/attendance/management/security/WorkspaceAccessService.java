package com.attendance.management.security;

import com.attendance.management.entity.UserDetails;
import com.attendance.management.repository.UserDetailsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Resolves the workspace role and reporting scope from the employee directory.
 *
 * <p>Only explicit {@code SupervisorId} links are used. The {@code ReportManager}
 * fields are retained for future imports but are not treated as a hierarchy
 * unless they contain an employee's UserName. Unmapped employees see only
 * themselves.</p>
 */
@Service
public class WorkspaceAccessService {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceAccessService.class);
    private static final long DIRECTORY_TTL_MILLIS = 2 * 60 * 1000L;

    private final UserDetailsRepository userDetailsRepository;
    private final Object directoryLock = new Object();
    private volatile Directory directory;
    private volatile long directoryExpiresAt;

    public WorkspaceAccessService(UserDetailsRepository userDetailsRepository) {
        this.userDetailsRepository = userDetailsRepository;
    }

    public WorkspaceAccess resolve(String username, String tokenRole) {
        String normalized = normalize(username);
        if (normalized == null) {
            return WorkspaceAccess.employee(null);
        }
        if (isAdministrator(tokenRole)) {
            return WorkspaceAccess.admin(normalized);
        }

        Directory snapshot = directory();
        DirUser self = snapshot.users().get(normalized);
        if (self == null) {
            log.warn("No active directory row found for workspace user {}", normalized);
            return WorkspaceAccess.employee(normalized);
        }

        WorkspaceRole role = roleOf(self.roleName(), tokenRole);
        if (role == WorkspaceRole.ADMIN) {
            return WorkspaceAccess.admin(normalized);
        }

        Set<String> visible = new LinkedHashSet<>();
        visible.add(normalized);
        if (role.isManager()) {
            collectDescendants(normalized, snapshot.children(), visible);
        }

        String supervisorId = self.supervisorId();
        String operationsManagerId = findOperationsManager(
                normalized, snapshot.users(), snapshot.children());
        log.debug("Workspace scope user={} role={} visible={} supervisor={} op={}",
                normalized, role, visible.size(), supervisorId, operationsManagerId);
        return new WorkspaceAccess(
                normalized, role, false, Set.copyOf(visible),
                supervisorId, operationsManagerId);
    }

    private static WorkspaceRole roleOf(String directoryRole, String tokenRole) {
        if (isAdministrator(tokenRole) || isAdministrator(directoryRole)) {
            return WorkspaceRole.ADMIN;
        }
        if ("operations manager".equalsIgnoreCase(trim(directoryRole))) {
            return WorkspaceRole.OPERATIONS_MANAGER;
        }
        if ("supervisor".equalsIgnoreCase(trim(directoryRole))) {
            return WorkspaceRole.SUPERVISOR;
        }
        return WorkspaceRole.EMPLOYEE;
    }

    private static boolean isAdministrator(String role) {
        String normalized = trim(role).toLowerCase(Locale.ROOT);
        return normalized.equals("admin")
                || normalized.equals("administrator")
                || normalized.equals("super_admin")
                || normalized.equals("groundops_admin")
                || normalized.equals("groundops_administrator");
    }

    private static void collectDescendants(String manager,
                                           Map<String, List<String>> children,
                                           Set<String> visible) {
        List<String> direct = children.get(manager);
        if (direct == null) {
            return;
        }
        for (String child : direct) {
            if (visible.add(child)) {
                collectDescendants(child, children, visible);
            }
        }
    }

    private static String findOperationsManager(String username,
                                                Map<String, DirUser> users,
                                                Map<String, List<String>> children) {
        Set<String> visited = new LinkedHashSet<>();
        String current = username;
        while (current != null && visited.add(current)) {
            DirUser user = users.get(current);
            if (user == null || user.supervisorId() == null) {
                return null;
            }
            String parent = user.supervisorId();
            DirUser manager = users.get(parent);
            if (manager == null) {
                return null;
            }
            if ("operations manager".equalsIgnoreCase(trim(manager.roleName()))) {
                return parent;
            }
            current = parent;
        }
        return null;
    }

    private Directory directory() {
        long now = System.currentTimeMillis();
        Directory cached = directory;
        if (cached != null && now < directoryExpiresAt) {
            return cached;
        }
        synchronized (directoryLock) {
            now = System.currentTimeMillis();
            if (directory != null && now < directoryExpiresAt) {
                return directory;
            }
            Directory loaded = loadDirectory();
            directory = loaded;
            directoryExpiresAt = now + DIRECTORY_TTL_MILLIS;
            return loaded;
        }
    }

    private Directory loadDirectory() {
        Map<String, DirUser> users = new LinkedHashMap<>();
        for (UserDetails user : userDetailsRepository.findAll()) {
            if (!isActive(user.getActive())) {
                continue;
            }
            String name = normalize(user.getUserName());
            if (name == null) {
                continue;
            }
            users.put(name, new DirUser(
                    name,
                    trim(user.getRoleName()),
                    normalize(user.getSupervisorId()),
                    normalize(user.getReportManager1()),
                    normalize(user.getReportManager2())));
        }

        Map<String, List<String>> children = new HashMap<>();
        for (DirUser user : users.values()) {
            if (user.supervisorId() != null && users.containsKey(user.supervisorId())) {
                children.computeIfAbsent(user.supervisorId(), ignored -> new ArrayList<>())
                        .add(user.userName());
            }
            if (user.reportManager1() != null && users.containsKey(user.reportManager1())) {
                children.computeIfAbsent(user.reportManager1(), ignored -> new ArrayList<>())
                        .add(user.userName());
            }
            if (user.reportManager2() != null && users.containsKey(user.reportManager2())) {
                children.computeIfAbsent(user.reportManager2(), ignored -> new ArrayList<>())
                        .add(user.userName());
            }
        }
        return new Directory(Map.copyOf(users), Map.copyOf(children));
    }

    private static boolean isActive(String value) {
        String normalized = trim(value).toLowerCase(Locale.ROOT);
        return normalized.equals("1") || normalized.equals("true") || normalized.equals("yes");
    }

    private static String normalize(String value) {
        String trimmed = trim(value);
        return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT).trim();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private record DirUser(
            String userName,
            String roleName,
            String supervisorId,
            String reportManager1,
            String reportManager2) {
    }

    private record Directory(
            Map<String, DirUser> users,
            Map<String, List<String>> children) {
    }
}
