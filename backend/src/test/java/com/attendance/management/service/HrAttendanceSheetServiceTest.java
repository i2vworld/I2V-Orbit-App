package com.attendance.management.service;

import com.attendance.management.dto.HrAttendanceSheetDto;
import com.attendance.management.dto.HrSheetEmployeeDto;
import com.attendance.management.entity.LeaveRecord;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.LeaveRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.repository.projection.AttendanceSheetRowProjection;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HrAttendanceSheetServiceTest {

    private final AttendanceRepository attendanceRepository = mock(AttendanceRepository.class);
    private final UserDetailsRepository userDetailsRepository = mock(UserDetailsRepository.class);
    private final LeaveRepository leaveRepository = mock(LeaveRepository.class);
    private final HrAttendanceSheetService service = new HrAttendanceSheetService(
            attendanceRepository, userDetailsRepository, leaveRepository);

    @Test
    void buildsDailyMatrixWithDuplicateResolutionLeavesAndDirectoryMetadata() {
        LocalDate start = LocalDate.of(2026, 9, 5); // Saturday
        LocalDate end = LocalDate.of(2026, 9, 7);   // Monday (6th is Sunday)

        when(attendanceRepository.findAttendanceSheetRows("2026-09-05", "2026-09-07"))
                .thenReturn(List.of(
                        row("1WZ010", "Alpha Attendance", "2026-09-05", "Absent", "0", "0",
                                "SOUTH UNIT 1", "BELLARY", "BELLARY", "Siruguppa"),
                        row("1WZ010", "Alpha Attendance", "2026-09-07", "StartedWork", "0", "2.5",
                                "SOUTH UNIT 1", "BELLARY", "BELLARY", "Siruguppa"),
                        row("1WZ020", "Beta Attendance", "2026-09-05", "FullDay", "0", "10.5",
                                "WEST 1", "SOLAPUR", "AKLUJ", "SOLAPUR"),
                        row("1WZ020", "Beta Attendance", "2026-09-05", "StartedWork", "1", "4.5",
                                "WEST 1", "SOLAPUR", "AKLUJ", "SOLAPUR")));

        UserDetails alpha = mock(UserDetails.class);
        when(alpha.getUserName()).thenReturn("1WZ010");
        when(alpha.getFirstName()).thenReturn("Alpha");
        when(alpha.getLastName()).thenReturn("I");
        when(alpha.getRoleName()).thenReturn("Field Officer");
        when(alpha.getGreytHR()).thenReturn("10010");
        when(alpha.getDateOfJoining()).thenReturn("2025-07-31T18:30:00.000+0000");
        when(alpha.getDateOfResignOrBreak()).thenReturn("0001-01-01T00:00:00.000+0000");
        when(alpha.getActive()).thenReturn("1");
        when(alpha.getUnitName()).thenReturn("SOUTH UNIT 1");

        UserDetails beta = mock(UserDetails.class);
        when(beta.getUserName()).thenReturn("1WZ020");
        when(beta.getFirstName()).thenReturn("Beta");
        when(beta.getLastName()).thenReturn("Kumar");
        when(beta.getRoleName()).thenReturn("Supervisor");
        when(beta.getGreytHR()).thenReturn("20020");
        when(beta.getDateOfJoining()).thenReturn("0001-01-01T00:00:00.000+0000");
        when(beta.getDateOfResignOrBreak()).thenReturn("2026-08-31T18:30:00.000+0000");
        when(beta.getActive()).thenReturn("0");

        when(userDetailsRepository.findAll()).thenReturn(List.of(alpha, beta));
        List<LeaveRecord> leaves = List.of(
                leave("1WZ010", "Supervisor", "05-09-2026", "05-09-2026", "1"),
                leave("1WZ010", "Supervisor", "06-09-2026", "06-09-2026", "2"),
                leave("1WZ010", "Supervisor", "06-09-2026", "06-09-2026", "2"), // duplicate
                leave("1WZ010", "Supervisor", "07-09-2026", "07-09-2026", "3"),
                leave("1WZ010", "Supervisor", "08-09-2026", "08-09-2026", "0"), // not approved
                leave("1WZ020", "Supervisor", "05-09-2026", "05-09-2026", "4")); // rejected
        when(leaveRepository.findAll()).thenReturn(leaves);

        HrAttendanceSheetDto sheet = service.getSheet(start, end);

        assertThat(sheet.periodDays()).isEqualTo(3);
        assertThat(sheet.sundays()).isEqualTo(1);
        assertThat(sheet.days()).hasSize(3);
        assertThat(sheet.days().get(1).weekday()).isEqualTo("Sun");
        assertThat(sheet.days().get(1).sunday()).isTrue();
        assertThat(sheet.employees()).hasSize(2);

        HrSheetEmployeeDto alphaRow = sheet.employees().stream()
                .filter(employee -> employee.userId().equals("1WZ010"))
                .findFirst().orElseThrow();
        assertThat(alphaRow.employeeName()).isEqualTo("Alpha");
        assertThat(alphaRow.greytHR()).isEqualTo("10010");
        assertThat(alphaRow.dateOfJoining()).isEqualTo(LocalDate.of(2025, 8, 1));
        assertThat(alphaRow.dateOfResignOrBreak()).isNull();
        assertThat(alphaRow.role()).isEqualTo("Field Officer");
        assertThat(alphaRow.employeeStatus()).isEqualTo("Active");
        // 5 Sep absent but covered by approved leave, 6 Sep Sunday leave, 7 Sep
        // present: approved leave overlays an absent/empty day but never replaces
        // an actual present status.
        assertThat(alphaRow.dailyStatuses()).containsExactly("L", "L", "P");
        assertThat(alphaRow.presentDays()).isEqualTo(1);
        assertThat(alphaRow.fullDays()).isZero();
        assertThat(alphaRow.absentDays()).isZero();
        assertThat(alphaRow.approvedLeaves()).isEqualTo(3);
        assertThat(alphaRow.payableDays()).isEqualTo(3);
        assertThat(alphaRow.travelledKms()).isEqualTo(2.5);

        HrSheetEmployeeDto betaRow = sheet.employees().stream()
                .filter(employee -> employee.userId().equals("1WZ020"))
                .findFirst().orElseThrow();
        assertThat(betaRow.employeeName()).isEqualTo("Beta Kumar");
        assertThat(betaRow.employeeStatus()).isEqualTo("Inactive");
        assertThat(betaRow.dateOfResignOrBreak()).isEqualTo(LocalDate.of(2026, 9, 1));
        // FullDay outranks the duplicate StartedWork row; Sunday with no record is OFF.
        assertThat(betaRow.dailyStatuses()).containsExactly("P", "OFF", "NM");
        assertThat(betaRow.presentDays()).isEqualTo(1);
        assertThat(betaRow.fullDays()).isEqualTo(1);
        assertThat(betaRow.nightHalts()).isEqualTo(1);
        assertThat(betaRow.travelledKms()).isEqualTo(15.0);
        assertThat(betaRow.approvedLeaves()).isZero();
        assertThat(betaRow.payableDays()).isEqualTo(1);
    }

    @Test
    void rejectsRangesBeyondTheCapAndReversedRanges() {
        assertThatThrownBy(() -> service.getSheet(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 1)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("92 days");
        assertThatThrownBy(() -> service.getSheet(
                LocalDate.of(2026, 9, 30), LocalDate.of(2026, 9, 29)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("startDate");
    }

    private static AttendanceSheetRowProjection row(String userId,
                                                    String name,
                                                    String date,
                                                    String status,
                                                    String nightHalt,
                                                    String km,
                                                    String unit,
                                                    String squad,
                                                    String territory,
                                                    String fot) {
        return new SheetRow(userId, name, date, status, nightHalt, km, unit, squad, territory, fot);
    }

    private static LeaveRecord leave(String userId,
                                     String role,
                                     String from,
                                     String to,
                                     String status) {
        LeaveRecord record = mock(LeaveRecord.class);
        when(record.getUserId()).thenReturn(userId);
        when(record.getRoleName()).thenReturn(role);
        when(record.getFromDate()).thenReturn(from);
        when(record.getToDate()).thenReturn(to);
        when(record.getStatusCode()).thenReturn(status);
        return record;
    }

    private record SheetRow(
            String userId,
            String employeeName,
            String attendanceDate,
            String attendanceStatus,
            String nightHalt,
            String approvedKilometers,
            String unitName,
            String squadName,
            String territoryName,
            String fotName
    ) implements AttendanceSheetRowProjection {
        @Override
        public String getUserId() {
            return userId;
        }

        @Override
        public String getEmployeeName() {
            return employeeName;
        }

        @Override
        public String getAttendanceDate() {
            return attendanceDate;
        }

        @Override
        public String getAttendanceStatus() {
            return attendanceStatus;
        }

        @Override
        public String getNightHalt() {
            return nightHalt;
        }

        @Override
        public String getApprovedKilometers() {
            return approvedKilometers;
        }

        @Override
        public String getUnitName() {
            return unitName;
        }

        @Override
        public String getSquadName() {
            return squadName;
        }

        @Override
        public String getTerritoryName() {
            return territoryName;
        }

        @Override
        public String getFotName() {
            return fotName;
        }
    }
}
