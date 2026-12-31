package com.attendance.management.security;

import com.attendance.management.entity.UserDetails;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.service.RoleFeatureService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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
 * <p>Explicit {@code SupervisorId} links are authoritative and may contain
 * several supervisor UserNames separated by commas. The {@code ReportManager}
 * fields are also treated as hierarchy links when they contain an employee's
 * UserName. For an active Field Officer with no explicit manager, the service
 * falls back to the single active Supervisor in the same L4 territory.
 * Ambiguous territories and employees without a territory remain self-only.
 * No name-based inference is used.</p>
 */
@Service
public class WorkspaceAccessService {

    private static final Logger log = LoggerFactory.getLogger(WorkspaceAccessService.class);
    private static final long DIRECTORY_TTL_MILLIS = 2 * 60 * 1000L;

    private final UserDetailsRepository userDetailsRepository;
    private final RoleFeatureService roleFeatureService;
    private final Object directoryLock = new Object();
    private volatile Directory directory;
    private volatile long directoryExpiresAt;

    @Autowired
    public WorkspaceAccessService(UserDetailsRepository userDetailsRepository,
                                  RoleFeatureService roleFeatureService) {
        this.userDetailsRepository = userDetailsRepository;
        this.roleFeatureService = roleFeatureService;
    }

    public WorkspaceAccessService(UserDetailsRepository userDetailsRepository) {
        this(userDetailsRepository, null);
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

        String supervisorId = String.join(",", self.supervisorIds());
        String operationsManagerId = findOperationsManager(
                normalized, snapshot.users());
        boolean allAttendance = false;
        if (role != WorkspaceRole.OPERATIONS_MANAGER
                && role != WorkspaceRole.SUPERVISOR
                && roleFeatureService != null) {
            Set<String> features = roleFeatureService.activeFeatureAliases(normalized);
            allAttendance = features.contains("FIELDFORCE");
        }
        log.debug("Workspace scope user={} role={} visible={} supervisor={} op={} allAttendance={}",
                normalized, role, visible.size(), supervisorId, operationsManagerId, allAttendance);
        return new WorkspaceAccess(
                normalized, role, false, Set.copyOf(visible),
                supervisorId, operationsManagerId, allAttendance);
    }

    private static WorkspaceRole roleOf(String directoryRole, String tokenRole) {
        if (isAdministrator(tokenRole) || isAdministrator(directoryRole)) {
            return WorkspaceRole.ADMIN;
        }
        if ("operations manager".equalsIgnoreCase(trim(directoryRole))) {
            return WorkspaceRole.OPERATIONS_MANAGER;
        }
        if (isProjectManagerRole(directoryRole)) {
            return WorkspaceRole.PROJECT_MANAGER;
        }
        if (isFinanceRole(directoryRole)) {
            return WorkspaceRole.FINANCE;
        }
        if ("supervisor".equalsIgnoreCase(trim(directoryRole))) {
            return WorkspaceRole.SUPERVISOR;
        }
        return WorkspaceRole.EMPLOYEE;
    }

    private static boolean isFinanceRole(String role) {
        String normalized = trim(role).toLowerCase(Locale.ROOT);
        return normalized.equals("finance") || normalized.startsWith("finance ");
    }

    private static boolean isProjectManagerRole(String role) {
        String normalized = trim(role).toLowerCase(Locale.ROOT);
        return normalized.equals("project manager")
                || normalized.equals("project manager (pm)");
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
                                                Map<String, DirUser> users) {
        Set<String> visited = new LinkedHashSet<>();
        Set<String> operationsManagers = new LinkedHashSet<>();
        List<String> pending = new ArrayList<>();
        pending.add(username);
        while (!pending.isEmpty()) {
            String current = pending.remove(pending.size() - 1);
            if (!visited.add(current)) {
                continue;
            }
            DirUser user = users.get(current);
            if (user == null) {
                continue;
            }
            for (String managerId : user.managerIds()) {
                DirUser manager = users.get(managerId);
                if (manager == null) {
                    continue;
                }
                if ("operations manager".equalsIgnoreCase(trim(manager.roleName()))) {
                    operationsManagers.add(managerId);
                }
                pending.add(managerId);
            }
        }
        return operationsManagers.size() == 1
                ? operationsManagers.iterator().next()
                : null;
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
                    normalize(user.getTerritoryName()),
                    normalizeIds(user.getSupervisorId()),
                    normalizeIds(user.getReportManager1(), user.getReportManager2())));
        }

        Map<String, List<String>> supervisorsByTerritory = new HashMap<>();
        for (DirUser user : users.values()) {
            if (isSupervisorRole(user.roleName()) && user.territoryName() != null) {
                supervisorsByTerritory
                        .computeIfAbsent(user.territoryName(), ignored -> new ArrayList<>())
                        .add(user.userName());
            }
        }

        Map<String, List<String>> children = new HashMap<>();
        for (DirUser user : users.values()) {
            List<String> managerIds = user.managerIds();
            for (String managerId : managerIds) {
                if (!managerId.equals(user.userName()) && users.containsKey(managerId)) {
                    children.computeIfAbsent(managerId, ignored -> new ArrayList<>())
                            .add(user.userName());
                }
            }
            if (managerIds.isEmpty()
                    && isFieldOfficerRole(user.roleName())
                    && user.territoryName() != null) {
                List<String> supervisors = supervisorsByTerritory.get(user.territoryName());
                if (supervisors != null && supervisors.size() == 1
                        && !supervisors.get(0).equals(user.userName())) {
                    children.computeIfAbsent(supervisors.get(0), ignored -> new ArrayList<>())
                            .add(user.userName());
                }
            }
        }
        return new Directory(Map.copyOf(users), Map.copyOf(children));
    }

    private static boolean isSupervisorRole(String role) {
        return "supervisor".equalsIgnoreCase(trim(role));
    }

    private static boolean isFieldOfficerRole(String role) {
        String normalized = trim(role).toLowerCase(Locale.ROOT);
        return normalized.equals("field officer")
                || normalized.contains("field officer")
                || normalized.equals("fo")
                || normalized.equals("fo cp")
                || normalized.equals("t2t")
                || normalized.contains("field of");
    }

    private static boolean isActive(String value) {
        String normalized = trim(value).toLowerCase(Locale.ROOT);
        return normalized.equals("1") || normalized.equals("true") || normalized.equals("yes");
    }

    private static String normalize(String value) {
        String trimmed = trim(value);
        return trimmed.isEmpty() ? null : trimmed.toLowerCase(Locale.ROOT).trim();
    }

    private static List<String> normalizeIds(String... values) {
        Set<String> ids = new LinkedHashSet<>();
        for (String value : values) {
            String trimmed = trim(value);
            if (trimmed.isEmpty()) {
                continue;
            }
            for (String part : trimmed.split(",")) {
                String normalized = normalize(part);
                if (normalized != null) {
                    ids.add(normalized);
                }
            }
        }
        return List.copyOf(ids);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private record DirUser(
            String userName,
            String roleName,
            String territoryName,
            List<String> supervisorIds,
            List<String> reportManagerIds) {

        List<String> managerIds() {
            if (supervisorIds.isEmpty()) {
                return reportManagerIds;
            }
            if (reportManagerIds.isEmpty()) {
                return supervisorIds;
            }
            Set<String> combined = new LinkedHashSet<>(supervisorIds);
            combined.addAll(reportManagerIds);
            return List.copyOf(combined);
        }
    }

    private record Directory(
            Map<String, DirUser> users,
            Map<String, List<String>> children) {
    }
}
