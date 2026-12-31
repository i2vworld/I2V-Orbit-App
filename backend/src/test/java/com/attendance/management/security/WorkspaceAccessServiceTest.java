package com.attendance.management.security;

import com.attendance.management.entity.UserDetails;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.service.RoleFeatureService;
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
    void fieldOfficerWithoutExplicitManagerUsesUniqueTerritorySupervisor() {
        UserDetails supervisor = user("SUP-1", "Supervisor", null, "1", "BELLARY");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", null, "1", "BELLARY");
        UserDetails other = user("FO-2", "Field Officer", null, "1", "OTHER");
        when(repository.findAll()).thenReturn(List.of(supervisor, fieldOfficer, other));

        WorkspaceAccess supervisorAccess = service.resolve("SUP-1", "Supervisor");
        WorkspaceAccess fieldOfficerAccess = service.resolve("FO-1", "Field Officer");

        assertThat(supervisorAccess.visibleUserNames())
                .containsExactlyInAnyOrder("sup-1", "fo-1");
        assertThat(fieldOfficerAccess.visibleUserNames()).containsExactly("fo-1");
    }

    @Test
    void ambiguousTerritoryDoesNotCreateFallbackEdge() {
        UserDetails supervisorOne = user("SUP-1", "Supervisor", null, "1", "BELLARY");
        UserDetails supervisorTwo = user("SUP-2", "Supervisor", null, "1", "BELLARY");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", null, "1", "BELLARY");
        when(repository.findAll()).thenReturn(List.of(supervisorOne, supervisorTwo, fieldOfficer));

        WorkspaceAccess supervisorAccess = service.resolve("SUP-1", "Supervisor");

        assertThat(supervisorAccess.visibleUserNames()).containsExactly("sup-1");
    }

    @Test
    void explicitSupervisorWinsOverTerritoryFallback() {
        UserDetails territorySupervisor = user("SUP-1", "Supervisor", null, "1", "BELLARY");
        UserDetails explicitSupervisor = user("SUP-2", "Supervisor", null, "1", "OTHER");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", "SUP-2", "1", "BELLARY");
        when(repository.findAll()).thenReturn(
                List.of(territorySupervisor, explicitSupervisor, fieldOfficer));

        WorkspaceAccess territoryAccess = service.resolve("SUP-1", "Supervisor");
        WorkspaceAccess explicitAccess = service.resolve("SUP-2", "Supervisor");

        assertThat(territoryAccess.visibleUserNames()).containsExactly("sup-1");
        assertThat(explicitAccess.visibleUserNames())
                .containsExactlyInAnyOrder("sup-2", "fo-1");
    }

    @Test
    void fieldOfficerWithMultipleSupervisorsAttachesToEach() {
        UserDetails supervisorOne = user("SUP-1", "Supervisor", null, "1");
        UserDetails supervisorTwo = user("SUP-2", "Supervisor", null, "1");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", "SUP-1, SUP-2", "1");
        when(repository.findAll()).thenReturn(
                List.of(supervisorOne, supervisorTwo, fieldOfficer));

        WorkspaceAccess first = service.resolve("SUP-1", "Supervisor");
        WorkspaceAccess second = service.resolve("SUP-2", "Supervisor");

        assertThat(first.visibleUserNames())
                .containsExactlyInAnyOrder("sup-1", "fo-1");
        assertThat(second.visibleUserNames())
                .containsExactlyInAnyOrder("sup-2", "fo-1");
    }

    @Test
    void unknownSupervisorIdDoesNotHideValidSupervisor() {
        UserDetails supervisor = user("SUP-1", "Supervisor", null, "1");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", "MISSING,SUP-1", "1");
        when(repository.findAll()).thenReturn(List.of(supervisor, fieldOfficer));

        WorkspaceAccess access = service.resolve("SUP-1", "Supervisor");

        assertThat(access.visibleUserNames())
                .containsExactlyInAnyOrder("sup-1", "fo-1");
    }

    @Test
    void operationsManagerIsFoundThroughSupervisorChain() {
        UserDetails operationsManager = user("OP-1", "Operations Manager", null, "1");
        UserDetails supervisor = user("SUP-1", "Supervisor", "OP-1", "1");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", "SUP-1", "1");
        when(repository.findAll()).thenReturn(
                List.of(operationsManager, supervisor, fieldOfficer));

        WorkspaceAccess supervisorAccess = service.resolve("SUP-1", "Supervisor");
        WorkspaceAccess fieldOfficerAccess = service.resolve("FO-1", "Field Officer");

        assertThat(supervisorAccess.operationsManagerId()).isEqualTo("op-1");
        assertThat(fieldOfficerAccess.operationsManagerId()).isEqualTo("op-1");
    }

    @Test
    void projectManagerIsRecognisedAsAdvanceApproverRoleWithoutChangingOtherScopes() {
        UserDetails projectManager = user("PM-1", "Project manager", null, "1");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", "PM-1", "1");
        when(repository.findAll()).thenReturn(List.of(projectManager, fieldOfficer));

        WorkspaceAccess access = service.resolve("PM-1", "Project manager");

        assertThat(access.role()).isEqualTo(WorkspaceRole.PROJECT_MANAGER);
        assertThat(access.role().isAdvanceApprover()).isTrue();
        assertThat(access.role().isManager()).isFalse();
        assertThat(access.visibleUserNames()).containsExactly("pm-1");
    }

    @Test
    void financeIsRecognisedWithOwnScopeAndFinanceAuthority() {
        UserDetails finance = user("FIN-1", "Finance", null, "1");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", "FIN-1", "1");
        when(repository.findAll()).thenReturn(List.of(finance, fieldOfficer));

        WorkspaceAccess access = service.resolve("FIN-1", "Finance");

        assertThat(access.role()).isEqualTo(WorkspaceRole.FINANCE);
        assertThat(access.role().isFinance()).isTrue();
        assertThat(access.role().isAdvanceApprover()).isFalse();
        assertThat(access.role().isManager()).isFalse();
        assertThat(access.visibleUserNames()).containsExactly("fin-1");
    }

    @Test
    void adminTokenGetsOrganizationWideScope() {
        WorkspaceAccess access = service.resolve("Admin", "Admin");

        assertThat(access.isAdmin()).isTrue();
        assertThat(access.canView("anything")).isTrue();
    }

    @Test
    void fieldForceFeatureGrantsAttendanceReportScopeWithoutChangingManagerScope() {
        UserDetails hrUser = user("HRM-1", "Hrmanager", null, "1");
        UserDetails otherEmployee = user("EMP-1", "Field Officer", null, "1");
        when(repository.findAll()).thenReturn(List.of(hrUser, otherEmployee));
        RoleFeatureService features = mock(RoleFeatureService.class);
        when(features.activeFeatureAliases("hrm-1"))
                .thenReturn(java.util.Set.of("FIELDFORCE", "HOME"));
        WorkspaceAccessService featureService = new WorkspaceAccessService(repository, features);

        WorkspaceAccess access = featureService.resolve("HRM-1", "Hrmanager");

        assertThat(access.role()).isEqualTo(WorkspaceRole.EMPLOYEE);
        assertThat(access.visibleUserNames()).containsExactly("hrm-1");
        assertThat(access.allEmployees()).isFalse();
        assertThat(access.canViewAllAttendance()).isTrue();
        assertThat(access.canView("EMP-1")).isFalse();
    }

    @Test
    void withoutFieldForceFeatureEmployeeRemainsSelfScoped() {
        UserDetails hrUser = user("HRE-1", "Hrexecutive", null, "1");
        when(repository.findAll()).thenReturn(List.of(hrUser));
        RoleFeatureService features = mock(RoleFeatureService.class);
        when(features.activeFeatureAliases("hre-1")).thenReturn(java.util.Set.of("HOME"));
        WorkspaceAccessService featureService = new WorkspaceAccessService(repository, features);

        WorkspaceAccess access = featureService.resolve("HRE-1", "Hrexecutive");

        assertThat(access.canViewAllAttendance()).isFalse();
        assertThat(access.visibleUserNames()).containsExactly("hre-1");
    }

    @Test
    void supervisorKeepsTeamScopeEvenWithFieldForceFeature() {
        UserDetails supervisor = user("SUP-1", "Supervisor", null, "1");
        UserDetails fieldOfficer = user("FO-1", "Field Officer", "SUP-1", "1");
        UserDetails other = user("OTHER", "Field Officer", null, "1");
        when(repository.findAll()).thenReturn(List.of(supervisor, fieldOfficer, other));
        RoleFeatureService features = mock(RoleFeatureService.class);
        when(features.activeFeatureAliases("sup-1")).thenReturn(java.util.Set.of("FIELDFORCE"));
        WorkspaceAccessService featureService = new WorkspaceAccessService(repository, features);

        WorkspaceAccess access = featureService.resolve("SUP-1", "Supervisor");

        assertThat(access.canViewAllAttendance()).isFalse();
        assertThat(access.visibleUserNames()).containsExactlyInAnyOrder("sup-1", "fo-1");
    }

    private static UserDetails user(String userName, String role, String supervisor, String active) {
        return user(userName, role, supervisor, active, null);
    }

    private static UserDetails user(String userName, String role, String supervisor,
                                    String active, String territory) {
        UserDetails user = mock(UserDetails.class);
        when(user.getUserName()).thenReturn(userName);
        when(user.getRoleName()).thenReturn(role);
        when(user.getSupervisorId()).thenReturn(supervisor);
        when(user.getReportManager1()).thenReturn(null);
        when(user.getReportManager2()).thenReturn(null);
        when(user.getTerritoryName()).thenReturn(territory);
        when(user.getActive()).thenReturn(active);
        return user;
    }
}
