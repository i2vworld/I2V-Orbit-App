package com.attendance.management.security;

import com.attendance.management.entity.UserDetails;
import com.attendance.management.repository.UserDetailsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WorkspaceAccessServiceTest {

    @Mock
    private UserDetailsRepository repository;

    private WorkspaceAccessService service;

    @BeforeEach
    void setUp() {
        service = new WorkspaceAccessService(repository);
    }

    @Test
    void supervisorReceivesExplicitDescendantsOnly() {
        UserDetails supervisor = user("SUP-1", "Supervisor", null, "1");
        UserDetails employeeOne = user("EMP-1", "Field Officer", "SUP-1", "1");
        UserDetails employeeTwo = user("EMP-2", "Field Officer", "SUP-1", "1");
        UserDetails other = user("OTHER", "Field Officer", null, "1");
        when(repository.findAll()).thenReturn(List.of(
                supervisor, employeeOne, employeeTwo, other));

        WorkspaceAccess access = service.resolve("SUP-1", "Supervisor");

        assertThat(access.role()).isEqualTo(WorkspaceRole.SUPERVISOR);
        assertThat(access.visibleUserNames())
                .containsExactlyInAnyOrder("sup-1", "emp-1", "emp-2");
        assertThat(access.canView("OTHER")).isFalse();
    }

    @Test
    void employeeReceivesOwnScopeOnly() {
        UserDetails employee = user("EMP-1", "Field Officer", "SUP-1", "1");
        UserDetails supervisor = user("SUP-1", "Supervisor", null, "1");
        when(repository.findAll()).thenReturn(List.of(employee, supervisor));

        WorkspaceAccess access = service.resolve("EMP-1", "Head Office");

        assertThat(access.role()).isEqualTo(WorkspaceRole.EMPLOYEE);
        assertThat(access.visibleUserNames()).containsExactly("emp-1");
    }

    @Test
    void inactiveManagerDoesNotCreateAnEdge() {
        UserDetails inactiveSupervisor = user("SUP-1", "Supervisor", null, "0");
        UserDetails employee = user("EMP-1", "Field Officer", "SUP-1", "1");
        when(repository.findAll()).thenReturn(List.of(inactiveSupervisor, employee));

        WorkspaceAccess access = service.resolve("EMP-1", "Head Office");

        assertThat(access.visibleUserNames()).containsExactly("emp-1");
    }

    @Test
    void adminTokenGetsOrganizationWideScope() {
        WorkspaceAccess access = service.resolve("Admin", "Admin");

        assertThat(access.isAdmin()).isTrue();
        assertThat(access.canView("anything")).isTrue();
    }

    private static UserDetails user(String userName, String role, String supervisor, String active) {
        UserDetails user = mock(UserDetails.class);
        when(user.getUserName()).thenReturn(userName);
        when(user.getRoleName()).thenReturn(role);
        when(user.getSupervisorId()).thenReturn(supervisor);
        when(user.getReportManager1()).thenReturn(null);
        when(user.getReportManager2()).thenReturn(null);
        when(user.getActive()).thenReturn(active);
        return user;
    }
}
