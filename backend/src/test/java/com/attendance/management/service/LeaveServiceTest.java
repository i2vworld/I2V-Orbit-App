package com.attendance.management.service;

import com.attendance.management.dto.LeaveDto;
import com.attendance.management.dto.LeavePageResponse;
import com.attendance.management.entity.LeaveRecord;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.LeaveRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock
    private LeaveRepository repository;

    private LeaveService service;

    @BeforeEach
    void setUp() {
        service = new LeaveService(repository);
    }

    @Test
    void returnsStatsOptionsAndNewestRowsFirst() {
        List<LeaveRecord> leaves = allLeaves();
        when(repository.findAll()).thenReturn(leaves);

        LeavePageResponse response = service.getLeaves(
                null, null, null, null, null, null, null, null, null, null,
                null, null, null, 0, 2);

        assertThat(response.stats().total()).isEqualTo(4);
        assertThat(response.stats().notApprovedCount()).isEqualTo(1);
        assertThat(response.stats().supervisorApprovedCount()).isEqualTo(1);
        assertThat(response.stats().omApprovedCount()).isZero();
        assertThat(response.stats().financeApprovedCount()).isEqualTo(1);
        assertThat(response.stats().rejectedCount()).isEqualTo(1);
        assertThat(response.totalElements()).isEqualTo(4);
        assertThat(response.totalPages()).isEqualTo(2);
        assertThat(response.content()).extracting(LeaveDto::id).containsExactly("2", "1");
        assertThat(response.content().getFirst().leaveDays()).isEqualTo(1);
        assertThat(response.content().get(1).leaveDays()).isEqualTo(2);
        assertThat(response.options().units()).containsExactly("East", "South", "West");
        assertThat(response.options().squads()).containsExactly("Alpha", "Beta", "Gamma");
        assertThat(response.options().territories())
                .containsExactly("East Town", "North", "South Town", "West Town");
        assertThat(response.options().fots()).containsExactly("FOT 1", "FOT 2", "FOT 3");
        assertThat(response.options().roles())
                .containsExactly("Field Officer", "Head Office", "Supervisor");
        assertThat(response.options().purposes()).containsExactly("Casual Leave", "Vacation");
        assertThat(response.content().getFirst().statusLabel()).isEqualTo("Not approved");
    }

    @Test
    void filtersByHierarchyStatusTextApproverAndOverlappingDates() {
        List<LeaveRecord> leaves = allLeaves();
        when(repository.findAll()).thenReturn(leaves);

        LeavePageResponse alpha = service.getLeaves(
                "south", "alpha", null, null, null, null, null, null, null, null,
                null, null, null, 0, 25);
        assertThat(alpha.content()).extracting(LeaveDto::id).containsExactly("1", "3");

        LeavePageResponse finance = service.getLeaves(
                null, null, null, null, null, null, null, null, null, 3,
                null, null, null, 0, 25);
        assertThat(finance.content()).extracting(LeaveDto::id).containsExactly("3");

        LeavePageResponse text = service.getLeaves(
                null, null, null, null, null, null, "u1", "ali", null, null,
                null, null, null, 0, 25);
        assertThat(text.content()).extracting(LeaveDto::id).containsExactly("1");

        LeavePageResponse approver = service.getLeaves(
                null, null, null, null, null, null, null, null, "manager", null,
                null, null, null, 0, 25);
        assertThat(approver.content()).extracting(LeaveDto::id).containsExactly("1", "4");

        LeavePageResponse overlap = service.getLeaves(
                null, null, null, null, null, null, null, null, null, null,
                LocalDate.of(2026, 9, 28), LocalDate.of(2026, 10, 1),
                null, 0, 25);
        assertThat(overlap.content()).extracting(LeaveDto::id).containsExactly("2", "1");

        LeavePageResponse approvedOn = service.getLeaves(
                null, null, null, null, null, null, null, null, null, null,
                null, null, LocalDate.of(2026, 6, 20), 0, 25);
        assertThat(approvedOn.content()).extracting(LeaveDto::id).containsExactly("3");
    }

    @Test
    void statusStatsReflectOtherFilters() {
        List<LeaveRecord> leaves = allLeaves();
        when(repository.findAll()).thenReturn(leaves);

        LeavePageResponse response = service.getLeaves(
                null, "Alpha", null, null, null, null, null, null, null, null,
                null, null, null, 0, 25);

        assertThat(response.stats().total()).isEqualTo(2);
        assertThat(response.stats().supervisorApprovedCount()).isEqualTo(1);
        assertThat(response.stats().financeApprovedCount()).isEqualTo(1);
        assertThat(response.totalElements()).isEqualTo(2);
    }

    @Test
    void invalidDateRangeIsRejected() {
        assertThatThrownBy(() -> service.getLeaves(
                null, null, null, null, null, null, null, null, null, null,
                LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 1),
                null, 0, 25))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("startDate");
    }

    private List<LeaveRecord> allLeaves() {
        LeaveRecord supervisorLeave = leave(
                "1", "U1", "Alice", "Field Officer", "South", "Alpha", "North",
                "FOT 1", "28-09-2026", "29-09-2026", "Casual Leave",
                "M1", "Manager One", "1", "2026-09-27T02:00:00.000+0000",
                "Family function", "");
        LeaveRecord pendingLeave = leave(
                "2", "U2", "Bob", "Supervisor", "West", "Beta", "West Town",
                "FOT 2", "01-10-2026", "01-10-2026", "Vacation",
                null, null, "0", "0001-01-01T00:00:00.000+0000",
                "Personal work", "");
        LeaveRecord financeLeave = leave(
                "3", "U3", "Carol", "Head Office", "South", "Alpha", "South Town",
                null, "24-06-2026", "05-07-2026", "Casual Leave",
                "F1", "Finance One", "3", "2026-06-20T05:00:00.000+0000",
                "Medical leave", "Approved");
        LeaveRecord rejectedLeave = leave(
                "4", "U4", "Dan", "Field Officer", "East", "Gamma", "East Town",
                "FOT 3", "21-03-2026", "21-03-2026", "Vacation",
                "M2", "Manager Two", "4", "2026-03-20T05:00:00.000+0000",
                "Personal work", "Not approved");
        return List.of(supervisorLeave, pendingLeave, financeLeave, rejectedLeave);
    }

    private LeaveRecord leave(
            String id,
            String userId,
            String employeeName,
            String role,
            String unit,
            String squad,
            String territory,
            String fot,
            String fromDate,
            String toDate,
            String purpose,
            String approvedById,
            String approvedByName,
            String statusCode,
            String approvedDate,
            String remarks,
            String approvalRemarks) {
        LeaveRecord leave = mock(LeaveRecord.class);
        when(leave.getId()).thenReturn(id);
        when(leave.getUserId()).thenReturn(userId);
        when(leave.getEmployeeName()).thenReturn(employeeName);
        when(leave.getRoleName()).thenReturn(role);
        when(leave.getUnitName()).thenReturn(unit);
        when(leave.getSquadName()).thenReturn(squad);
        when(leave.getTerritoryName()).thenReturn(territory);
        when(leave.getFotName()).thenReturn(fot);
        when(leave.getFromDate()).thenReturn(fromDate);
        when(leave.getToDate()).thenReturn(toDate);
        when(leave.getPurpose()).thenReturn(purpose);
        when(leave.getApprovedById()).thenReturn(approvedById);
        when(leave.getApprovedByName()).thenReturn(approvedByName);
        when(leave.getStatusCode()).thenReturn(statusCode);
        when(leave.getApprovedDate()).thenReturn(approvedDate);
        when(leave.getRemarks()).thenReturn(remarks);
        when(leave.getApprovalRemarks()).thenReturn(approvalRemarks);
        return leave;
    }
}
