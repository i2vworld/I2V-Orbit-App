package com.attendance.management.service;

import com.attendance.management.dto.LeaveNotificationDto;
import com.attendance.management.dto.LeaveNotificationResponseDto;
import com.attendance.management.entity.LeaveRecord;
import com.attendance.management.repository.LeaveRepository;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LeaveServiceTest {

    @AfterEach
    void clearScope() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void operationsManagerGetsFieldLeaveAlertsForBothApprovalStages() throws Exception {
        LeaveRepository repository = mock(LeaveRepository.class);
        when(repository.findAll()).thenReturn(List.of(
                leave("l1", "1wz602", "Akshay", "Field Officer", "10-01-2027", "0"),
                leave("l2", "1wz600", "Shekhar", "Field Officer", "12-01-2027", "1"),
                leave("l3", "1wz028", "Deepak", "Supervisor", "15-01-2027", "0"),
                leave("l4", "1wz601", "Jitendra", "Field Officer", "20-01-2027", "3"),
                leave("l5", "ho1", "Head Office", "Head Office", "22-01-2027", "0")));
        use(new WorkspaceAccess(
                "ajay", WorkspaceRole.OPERATIONS_MANAGER, false, Set.of("ajay"), null, null));

        LeaveNotificationResponseDto response = new LeaveService(repository).notifications();

        assertThat(response.count()).isEqualTo(2);
        assertThat(response.items())
                .extracting(LeaveNotificationDto::requester,
                        LeaveNotificationDto::typeLabel,
                        LeaveNotificationDto::date)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(
                                "Shekhar", "Leave OM approval required",
                                java.time.LocalDate.of(2027, 1, 12)),
                        org.assertj.core.groups.Tuple.tuple(
                                "Akshay", "Leave approval required",
                                java.time.LocalDate.of(2027, 1, 10)));
    }

    @Test
    void supervisorGetsOnlyTeamPendingLeaves() throws Exception {
        LeaveRepository repository = mock(LeaveRepository.class);
        when(repository.findAll()).thenReturn(List.of(
                leave("l1", "1wz602", "Akshay", "Field Officer", "10-01-2027", "0"),
                leave("l2", "other-fo", "Other Team", "Field Officer", "12-01-2027", "0"),
                leave("l3", "1wz601", "Jitendra", "Field Officer", "20-01-2027", "1")));
        use(new WorkspaceAccess(
                "1wz028", WorkspaceRole.SUPERVISOR, false,
                Set.of("1wz028", "1wz602", "1wz601"), null, null));

        LeaveNotificationResponseDto response = new LeaveService(repository).notifications();

        assertThat(response.count()).isEqualTo(1);
        assertThat(response.items())
                .extracting(LeaveNotificationDto::requester, LeaveNotificationDto::typeLabel)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(
                        "Akshay", "Leave approval required"));
    }

    @Test
    void notificationsSortByRequestTimeNotFutureLeaveDate() throws Exception {
        LeaveRecord futureMay = leave("l1", "fo1", "Akshay", "Field Officer", "14-05-2027", "0");
        set(futureMay, "createdDate", "2026-12-14T03:49:58.216+0000");
        LeaveRecord newerRequest = leave("l2", "fo2", "Rohit", "Field Officer", "07-01-2027", "0");
        set(newerRequest, "createdDate", "2026-12-20T10:21:00.594+0000");
        LeaveRepository repository = mock(LeaveRepository.class);
        when(repository.findAll()).thenReturn(List.of(futureMay, newerRequest));
        use(WorkspaceAccess.admin("admin"));

        LeaveNotificationResponseDto response = new LeaveService(repository).notifications();

        assertThat(response.items())
                .extracting(LeaveNotificationDto::requester, LeaveNotificationDto::date,
                        LeaveNotificationDto::sortAt)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(
                                "Rohit", java.time.LocalDate.of(2026, 12, 20),
                                "2026-12-20T10:21:00.594Z"),
                        org.assertj.core.groups.Tuple.tuple(
                                "Akshay", java.time.LocalDate.of(2026, 12, 14),
                                "2026-12-14T03:49:58.216Z"));
    }

    @Test
    void fieldOfficerGetsNoLeaveApprovalAlerts() throws Exception {
        LeaveRepository repository = mock(LeaveRepository.class);
        when(repository.findAll()).thenReturn(List.of(
                leave("l1", "1wz602", "Akshay", "Field Officer", "10-01-2027", "0")));
        use(WorkspaceAccess.employee("1wz602"));

        LeaveNotificationResponseDto response = new LeaveService(repository).notifications();

        assertThat(response.count()).isZero();
        assertThat(response.items()).isEmpty();
    }

    private static void use(WorkspaceAccess access) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "test-token"));
    }

    private static LeaveRecord leave(String id, String userId, String name, String role,
                                     String fromDate, String status) throws Exception {
        Constructor<LeaveRecord> constructor = LeaveRecord.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        LeaveRecord record = constructor.newInstance();
        set(record, "id", id);
        set(record, "userId", userId);
        set(record, "employeeName", name);
        set(record, "roleName", role);
        set(record, "fromDate", fromDate);
        set(record, "toDate", fromDate);
        set(record, "statusCode", status);
        return record;
    }

    private static void set(LeaveRecord record, String field, String value) throws Exception {
        var declared = LeaveRecord.class.getDeclaredField(field);
        declared.setAccessible(true);
        declared.set(record, value);
    }
}
