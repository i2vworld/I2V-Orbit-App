package com.attendance.management.security;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class WorkspaceAccessTest {

    @Test
    void employeeCanOnlyViewOwnRecord() {
        WorkspaceAccess access = new WorkspaceAccess(
                "i00387", WorkspaceRole.EMPLOYEE, false,
                Set.of("i00387"), null, null);

        assertThat(access.canView("I00387")).isTrue();
        assertThat(access.canView("1WZ012")).isFalse();
        assertThat(access.isAdmin()).isFalse();
    }

    @Test
    void supervisorCanViewAssignedSubtree() {
        WorkspaceAccess access = new WorkspaceAccess(
                "1wz303", WorkspaceRole.SUPERVISOR, false,
                Set.of("1wz303", "1wz050", "1wz156"), null, null);

        assertThat(access.canView("1WZ303")).isTrue();
        assertThat(access.canView("I00387")).isFalse();
    }

    @Test
    void adminCanViewEverything() {
        WorkspaceAccess access = WorkspaceAccess.admin("Admin");

        assertThat(access.canView("AnyEmployee")).isTrue();
        assertThat(access.isAdmin()).isTrue();
        assertThat(access.cacheKey()).isEqualTo("rbac-all");
    }

    @Test
    void scopesHaveDifferentCacheNamespaces() {
        WorkspaceAccess employee = WorkspaceAccess.employee("I00387");
        WorkspaceAccess supervisor = new WorkspaceAccess(
                "1WZ303", WorkspaceRole.SUPERVISOR, false,
                Set.of("1wz303", "1wz050"), null, null);

        assertThat(employee.cacheKey()).isNotEqualTo(supervisor.cacheKey());
        assertThat(employee.cacheKey()).startsWith("rbac-");
    }
}
