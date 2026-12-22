package com.attendance.management.service;

import com.attendance.management.dto.AttendanceMetaDto;
import com.attendance.management.dto.AttendanceRecordDto;
import com.attendance.management.dto.AttendanceSummaryDto;
import com.attendance.management.dto.HierarchyNodeDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.entity.AttendanceRecord;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.repository.projection.HierarchyNameProjection;
import com.attendance.management.repository.projection.HierarchyStatsProjection;
import com.attendance.management.repository.projection.MetaProjection;
import com.attendance.management.repository.projection.StatusCountProjection;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.attendance.management.security.WorkspaceAccess;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {

    private static final String LATEST = "2026-09-29";

    @Mock
    private AttendanceRepository repository;

    @Mock
    private UserDetailsRepository userDetailsRepository;

    @Mock
    private AttendanceScopeSnapshotStore snapshotStore;

    private AttendanceService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        service = new AttendanceService(
                repository,
                userDetailsRepository,
                new AttendanceStatusClassifier(),
                new SnapshotCache(new ObjectMapper(), "", 300_000L, 40),
                snapshotStore);
    }

    @AfterEach
    void clearWorkspaceScope() {
        SecurityContextHolder.clearContext();
    }

    private static void useScope(WorkspaceAccess access) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "test-token"));
    }

    private static AttendanceScopeSnapshotStore.Row snapshotRow(
            String id,
            String date,
            String status,
            String user,
            String name,
            String l2Id,
            String l2Name,
            String l3Id,
            String l3Name,
            String l4Id,
            String l4Name,
            String l5Id,
            String l5Name) {
        return new AttendanceScopeSnapshotStore.Row(
                id, date, status, "2026-09-29T09:00:00", "2026-09-29T18:00:00", "09:00",
                user, name, user + "-local", "INDIA", "INDIA",
                l2Id, l2Name, l3Id, l3Name, l4Id, l4Name, l5Id, l5Name,
                "19.1", "74.1", "19.2", "74.2");
    }

    @Test
    void scopedEmployeeAttendanceIsServedFromTheScopedSnapshot() {
        AttendanceScopeSnapshotStore.Snapshot snapshot = new AttendanceScopeSnapshotStore.Snapshot(List.of(
                snapshotRow("a1", "2026-09-29", "FullDay", "u1", "Asha",
                        "L2002", "WEST 1", "L3001", "PUNE", "L4001", "Hinjawadi", "L5001", "Beat 1"),
                snapshotRow("a2", "2026-09-28", "Absent", "u1", "Asha",
                        "L2002", "WEST 1", "L3001", "PUNE", "L4001", "Hinjawadi", "L5001", "Beat 1")));
        when(snapshotStore.get(any())).thenReturn(snapshot);
        useScope(WorkspaceAccess.employee("u1"));

        AttendanceMetaDto meta = service.getMeta();
        assertThat(meta.minDate()).isEqualTo(LocalDate.of(2026, 9, 28));
        assertThat(meta.maxDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(meta.latestDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(meta.recordCount()).isEqualTo(2L);
        assertThat(meta.employeeCount()).isEqualTo(1L);
        assertThat(meta.statuses()).extracting(option -> option.value())
                .contains("FullDay", "Absent");

        List<HierarchyNodeDto> units = service.getUnits(
                LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 29));
        assertThat(units).hasSize(1);
        assertThat(units.getFirst().id()).isEqualTo("L2002");
        assertThat(units.getFirst().name()).isEqualTo("WEST 1");
        assertThat(units.getFirst().employeeCount()).isEqualTo(1L);
        assertThat(units.getFirst().recordCount()).isEqualTo(1L);

        AttendanceSummaryDto summary = service.getSummary(
                null, null, null, null, null,
                LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 29));
        assertThat(summary.employeeCount()).isEqualTo(1L);
        assertThat(summary.recordCount()).isEqualTo(1L);
        assertThat(summary.presentCount()).isEqualTo(1L);

        var records = service.getRecords(
                null, null, null, false, "asha", "FullDay",
                LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 29), 0, 20);
        assertThat(records.totalElements()).isEqualTo(1L);
        assertThat(records.content()).hasSize(1);
        AttendanceRecordDto record = records.content().getFirst();
        assertThat(record.employeeId()).isEqualTo("u1");
        assertThat(record.employeeName()).isEqualTo("Asha");
        assertThat(record.attendanceDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(record.statusCategory()).isEqualTo("present");
        assertThat(record.punchInTime()).isEqualTo("09:00 AM");
        assertThat(record.unitName()).isEqualTo("WEST 1");

        org.mockito.Mockito.verifyNoInteractions(repository);
    }

    @Test
    void metaUsesRealLatestDateAndMergesBlankStatus() {
        when(repository.findMeta()).thenReturn(new Meta(LATEST, LATEST, 167_421L, 1_111L));
        when(repository.countAllStatuses()).thenReturn(List.of(
                status("FullDay", 102_532L),
                status("StartedWork", 35_359L),
                status(null, 9_191L)
        ));

        AttendanceMetaDto meta = service.getMeta();

        assertThat(meta.minDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(meta.maxDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(meta.latestDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(meta.recordCount()).isEqualTo(167_421L);
        assertThat(meta.employeeCount()).isEqualTo(1_111L);
        assertThat(meta.statuses()).extracting(option -> option.value())
                .contains("FullDay", "StartedWork", "__BLANK__");
        assertThat(meta.statuses()).extracting(option -> option.label())
                .contains("Not marked");
    }

    @Test
    void unitsExcludeHistoricalNamesWithoutRecordsInTheDateRange() {
        when(repository.findUnitNames()).thenReturn(List.of(
                name("L2002", "West 1", 20L),
                name("L2003", "Old Unit", 4L)
        ));
        when(repository.findUnitStats(
                LATEST, LATEST,
                List.of("fullday", "present", "halfday", "startedwork"),
                "absent"
        )).thenReturn(List.of(stats("L2002", 336L, 329L, 9L, 338L, 310L)));

        List<HierarchyNodeDto> units = service.getUnits(
                LocalDate.of(2026, 9, 29),
                LocalDate.of(2026, 9, 29)
        );

        assertThat(units).hasSize(1);
        HierarchyNodeDto unit = units.getFirst();
        assertThat(unit.id()).isEqualTo("L2002");
        assertThat(unit.name()).isEqualTo("West 1");
        assertThat(unit.employeeCount()).isEqualTo(336L);
        assertThat(unit.presentCount()).isEqualTo(329L);
        assertThat(unit.absentCount()).isEqualTo(9L);
        assertThat(unit.recordCount()).isEqualTo(338L);
        assertThat(unit.presentPercent()).isEqualTo(97);
        assertThat(unit.locationCount()).isEqualTo(310);
        assertThat(units).extracting(HierarchyNodeDto::id).doesNotContain("L2003");
    }

    @Test
    void missingDatesResolveToTheLatestDateInTheDatabase() {
        when(repository.findMeta()).thenReturn(new Meta(LATEST, LATEST, 1L, 1L));
        when(repository.findUnitNames()).thenReturn(List.of());
        when(repository.findUnitStats(
                LATEST, LATEST,
                List.of("fullday", "present", "halfday", "startedwork"),
                "absent"
        )).thenReturn(List.of());

        assertThat(service.getUnits(null, null)).isEmpty();

        org.mockito.Mockito.verify(repository).findUnitStats(
                LATEST, LATEST,
                List.of("fullday", "present", "halfday", "startedwork"),
                "absent"
        );
    }

    @Test
    void startDateAfterEndDateIsRejected() {
        assertThatThrownBy(() -> service.getUnits(
                LocalDate.of(2026, 9, 30),
                LocalDate.of(2026, 9, 29)
        ))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("startDate");
    }

    @Test
    void summaryClassifiesRealStatusesAndKeepsUnknownsSeparate() {
        when(repository.summarise(
                LATEST, LATEST, null, null, null, 0, null, null
        )).thenReturn(List.of(
                status("FullDay", 2L),
                status("StartedWork", 1L),
                status("HalfDay", 1L),
                status("Absent", 1L),
                status(null, 1L),
                status("Mystery", 1L)
        ));
        when(repository.countDistinctEmployees(
                LATEST, LATEST, null, null, null, 0, null, null
        )).thenReturn(4L);

        AttendanceSummaryDto summary = service.getSummary(
                null, null, null, null, null,
                LocalDate.of(2026, 9, 29),
                LocalDate.of(2026, 9, 29)
        );

        assertThat(summary.employeeCount()).isEqualTo(4L);
        assertThat(summary.recordCount()).isEqualTo(7L);
        assertThat(summary.presentCount()).isEqualTo(4L);
        assertThat(summary.absentCount()).isEqualTo(1L);
        assertThat(summary.halfDayCount()).isEqualTo(1L);
        assertThat(summary.inProgressCount()).isEqualTo(1L);
        assertThat(summary.notMarkedCount()).isEqualTo(1L);
        assertThat(summary.unknownCount()).isEqualTo(1L);
        assertThat(summary.presentPercent()).isEqualTo(57);
        assertThat(summary.statusBreakdown()).extracting(item -> item.category())
                .contains("present", "in_progress", "half_day", "absent", "not_marked", "unknown");
    }

    @Test
    void recordsUseDirectoryNameWhenAttendanceFirstNameIsMissing() {
        AttendanceRecord record = org.mockito.Mockito.mock(AttendanceRecord.class);
        when(record.getId()).thenReturn("directory-name-1");
        when(record.getUserName()).thenReturn("1WZ013");
        when(record.getUserFirstName()).thenReturn(null);
        when(record.getAttendanceDate()).thenReturn(LATEST);
        when(record.getAttendanceStatus()).thenReturn("StartedWork");

        UserDetails directoryUser = org.mockito.Mockito.mock(UserDetails.class);
        when(directoryUser.getUserName()).thenReturn("1WZ013");
        when(directoryUser.getFirstName()).thenReturn("Vijayalaxmi");
        when(directoryUser.getLastName()).thenReturn("Bagale");
        when(userDetailsRepository.findByUserNameIn(any()))
                .thenReturn(List.of(directoryUser));

        when(repository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(record), PageRequest.of(0, 20), 1));

        PageResponse<AttendanceRecordDto> response = service.getRecords(
                null, null, null, false, null, null,
                LocalDate.of(2026, 9, 29),
                LocalDate.of(2026, 9, 29),
                0,
                20);

        assertThat(response.content().getFirst().employeeName())
                .isEqualTo("Vijayalaxmi Bagale");
        assertThat(response.content().getFirst().employeeId()).isEqualTo("1WZ013");
    }

    @Test
    void recordsUseFormattedPunchTimesAndFallbackNames() throws Exception {
        AttendanceRecord record = org.mockito.Mockito.mock(AttendanceRecord.class);
        when(record.getId()).thenReturn("1");
        when(record.getUserName()).thenReturn("1WZ013");
        when(record.getUserFirstName()).thenReturn(" ");
        when(record.getAttendanceDate()).thenReturn(LATEST);
        when(record.getAttendanceStatus()).thenReturn("StartedWork");
        when(record.getPunchInTime()).thenReturn("2026-09-29T09:06:12.123456");
        when(record.getPunchOutTime()).thenReturn("2026-09-29T19:02:45.123456+0000");
        when(record.getDuration()).thenReturn("00:00");
        when(record.getL2Id()).thenReturn("L2002");
        when(record.getL2Name()).thenReturn("West 1");
        when(record.getL3Id()).thenReturn("L30013");
        when(record.getL3Name()).thenReturn("NASHIK");
        when(record.getL4Id()).thenReturn("L400117");
        when(record.getL4Name()).thenReturn("Nashik F&V");
        when(record.getL5Id()).thenReturn("L50011");
        when(record.getL5Name()).thenReturn("Yeola");
        when(record.getL1Id()).thenReturn("INDIA");
        when(record.getL1Name()).thenReturn("INDIA");
        when(record.getPunchInLatitude()).thenReturn("19.606902");
        when(record.getPunchInLongitude()).thenReturn("74.6312544");
        when(record.getPunchOutLatitude()).thenReturn(" ");
        when(record.getPunchOutLongitude()).thenReturn(null);

        when(repository.findAll(
                any(Specification.class),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(record), PageRequest.of(0, 20), 1));

        PageResponse<AttendanceRecordDto> response = service.getRecords(
                null, null, null, false, null, null,
                LocalDate.of(2026, 9, 29),
                LocalDate.of(2026, 9, 29),
                0,
                20
        );

        assertThat(response.totalElements()).isEqualTo(1);
        AttendanceRecordDto dto = response.content().getFirst();
        assertThat(dto.employeeName()).isEqualTo("1WZ013");
        assertThat(dto.statusCategory()).isEqualTo("in_progress");
        assertThat(dto.punchInTime()).isEqualTo("09:06 AM");
        assertThat(dto.punchOutTime()).isEqualTo("07:02 PM");
        assertThat(dto.territoryName()).isEqualTo("Nashik F&V");
        assertThat(dto.fotId()).isEqualTo("L50011");
        assertThat(dto.fotName()).isEqualTo("Yeola");
        assertThat(dto.countryName()).isEqualTo("INDIA");
        assertThat(dto.punchInLatitude()).isEqualTo("19.606902");
        assertThat(dto.punchInLongitude()).isEqualTo("74.6312544");
        assertThat(dto.punchOutLatitude()).isNull();
        assertThat(dto.punchOutLongitude()).isNull();
    }

    private MetaProjection meta(String min, String max, Long records, Long employees) {
        return new Meta(min, max, records, employees);
    }

    private HierarchyNameProjection name(String id, String name, Long count) {
        return new Name(id, name, count);
    }

    private HierarchyStatsProjection stats(
            String id,
            Long employees,
            Long present,
            Long absent,
            Long records,
            Long locationCount
    ) {
        return new Stats(id, employees, present, absent, records, locationCount);
    }

    private StatusCountProjection status(String status, Long count) {
        return new Status(status, count);
    }

    private record Meta(String minDate, String maxDate, Long recordCount, Long employeeCount)
            implements MetaProjection {
        @Override
        public String getMinDate() {
            return minDate;
        }

        @Override
        public String getMaxDate() {
            return maxDate;
        }

        @Override
        public Long getRecordCount() {
            return recordCount;
        }

        @Override
        public Long getEmployeeCount() {
            return employeeCount;
        }
    }

    private record Name(String id, String name, Long useCount) implements HierarchyNameProjection {
        @Override
        public String getId() {
            return id;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public Long getUseCount() {
            return useCount;
        }
    }

    private record Stats(
            String id,
            Long employeeCount,
            Long presentCount,
            Long absentCount,
            Long recordCount,
            Long locationCount
    ) implements HierarchyStatsProjection {
        @Override
        public String getId() {
            return id;
        }

        @Override
        public Long getEmployeeCount() {
            return employeeCount;
        }

        @Override
        public Long getPresentCount() {
            return presentCount;
        }

        @Override
        public Long getAbsentCount() {
            return absentCount;
        }

        @Override
        public Long getRecordCount() {
            return recordCount;
        }

        @Override
        public Long getLocationCount() {
            return locationCount;
        }
    }

    private record Status(String status, Long recordCount) implements StatusCountProjection {
        @Override
        public String getStatus() {
            return status;
        }

        @Override
        public Long getRecordCount() {
            return recordCount;
        }
    }
}
