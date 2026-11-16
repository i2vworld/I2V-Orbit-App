package com.attendance.management.repository;

import com.attendance.management.entity.AttendanceRecord;
import com.attendance.management.repository.projection.EmployeeStatsProjection;
import com.attendance.management.repository.projection.HierarchyNameProjection;
import com.attendance.management.repository.projection.HierarchyStatsProjection;
import com.attendance.management.repository.projection.KilometresProjection;
import com.attendance.management.repository.projection.MetaProjection;
import com.attendance.management.repository.projection.NightHaltRecordProjection;
import com.attendance.management.repository.projection.StatusCountProjection;
import com.attendance.management.repository.projection.UserDirectoryProjection;
import com.attendance.management.repository.specification.AttendanceSpecifications;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:attendance-repo;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DATE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AttendanceRepositoryTest {

    private static final List<String> PRESENT =
            List.of("fullday", "present", "halfday", "startedwork");

    @Autowired
    private AttendanceRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void insertRows() {
        insert("1", "2026-09-29", "FullDay", "E1", "Ravi Kumar",
                "L2002", "West 1", "L3001", "Pune", "L4001", "Shivajinagar");
        insert("2", "2026-09-29", "Absent", "E2", "Sita Devi",
                "L2002", "West 1", "L3001", "Pune", "L4002", "Kothrud");
        insert("3", "2026-09-29", "StartedWork", "E1", "Ravi Kumar",
                "L2002", "West 1", "L3002", "Nashik", "L4003", "Nashik F&V");
        insert("4", "2026-09-29", null, "E4", "No Status",
                "L2002", "West 1", "L3002", "Nashik", "L4003", "Nashik F&V");
        insert("5", "2026-09-28", "Present", "E3", "Ajay Patil",
                "L2001", "South Unit 1", "L3003", "Bhopal", "L4004", "Guna");
    }

    @Test
    void metaAndLatestDateReflectTheStoredIsoRows() {
        MetaProjection meta = repository.findMeta();

        assertThat(meta.getMinDate()).isEqualTo("2026-09-28");
        assertThat(meta.getMaxDate()).isEqualTo("2026-09-29");
        assertThat(meta.getRecordCount()).isEqualTo(5L);
        assertThat(meta.getEmployeeCount()).isEqualTo(4L);
        assertThat(repository.findLatestDate()).isEqualTo("2026-09-29");
    }

    @Test
    void hierarchyNamesAndStatsCanBeJoinedByRealIds() {
        List<HierarchyNameProjection> names = repository.findUnitNames();
        List<HierarchyStatsProjection> stats = repository.findUnitStats(
                "2026-09-29", "2026-09-29", PRESENT, "absent");

        Map<String, HierarchyNameProjection> namesById = names.stream()
                .collect(Collectors.toMap(HierarchyNameProjection::getId, Function.identity()));
        Map<String, HierarchyStatsProjection> statsById = stats.stream()
                .collect(Collectors.toMap(HierarchyStatsProjection::getId, Function.identity()));

        assertThat(namesById).containsKeys("L2001", "L2002");
        assertThat(statsById).containsKey("L2002").doesNotContainKey("L2001");
        assertThat(statsById.get("L2002").getEmployeeCount()).isEqualTo(3L);
        assertThat(statsById.get("L2002").getPresentCount()).isEqualTo(2L);
        assertThat(statsById.get("L2002").getAbsentCount()).isEqualTo(1L);
        assertThat(statsById.get("L2002").getRecordCount()).isEqualTo(4L);
        assertThat(repository.findSquadNames("L2002"))
                .extracting(HierarchyNameProjection::getId)
                .containsExactlyInAnyOrder("L3001", "L3002");
        assertThat(repository.findTerritoryNames("L3002"))
                .extracting(HierarchyNameProjection::getId)
                .containsExactly("L4003");
    }

    @Test
    void statusSummarySupportsStatusBlankAndEmployeeSearchFilters() {
        Map<String, Long> all = repository.summarise(
                        "2026-09-29", "2026-09-29",
                        null, null, null, 0, null, null)
                .stream()
                .collect(Collectors.toMap(
                        item -> item.getStatus() == null ? "__blank__" : item.getStatus(),
                        StatusCountProjection::getRecordCount));

        assertThat(all).containsEntry("FullDay", 1L)
                .containsEntry("StartedWork", 1L)
                .containsEntry("Absent", 1L)
                .containsEntry("__blank__", 1L);

        List<StatusCountProjection> absent = repository.summarise(
                "2026-09-29", "2026-09-29",
                null, null, null, 1, "absent", null);
        assertThat(absent).hasSize(1);
        assertThat(absent.getFirst().getRecordCount()).isEqualTo(1L);

        List<StatusCountProjection> blank = repository.summarise(
                "2026-09-29", "2026-09-29",
                null, null, null, 2, null, null);
        assertThat(blank).hasSize(1);
        assertThat(blank.getFirst().getStatus()).isNull();

        long employees = repository.countDistinctEmployees(
                "2026-09-29", "2026-09-29",
                null, null, null, 0, null, "ravi");
        assertThat(employees).isEqualTo(1L);
    }

    @Test
    void specificationFiltersByNameHierarchyAndBlankStatus() {
        List<AttendanceRecord> matching = repository.findAll(
                AttendanceSpecifications.filtered(
                        java.time.LocalDate.of(2026, 9, 29),
                        java.time.LocalDate.of(2026, 9, 29),
                        null, null, null, false, null, "ravi"));
        assertThat(matching).hasSize(2);

        List<AttendanceRecord> unitRows = repository.findAll(
                AttendanceSpecifications.filtered(
                        java.time.LocalDate.of(2026, 9, 29),
                        java.time.LocalDate.of(2026, 9, 29),
                        "L2002", null, null, false, null, null));
        assertThat(unitRows).hasSize(4);

        List<AttendanceRecord> blank = repository.findAll(
                AttendanceSpecifications.filtered(
                        java.time.LocalDate.of(2026, 9, 29),
                        java.time.LocalDate.of(2026, 9, 29),
                        null, null, null, false, "__BLANK__", null));
        assertThat(blank).hasSize(1);
        assertThat(blank.getFirst().getAttendanceStatus()).isNull();
    }

    @Test
    void blankHierarchySpecificationReturnsOnlyRowsOutsideTheSquadTable() {
        jdbcTemplate.update(
                """
                insert into dbo.Attendence
                    (_id, Date, AttendenceStatus, UserName, UserFirstName, L1Name, L2Name, L3Name, L4Name)
                values ('90', '2026-09-29', 'FullDay', 'E90', 'No Squad', 'INDIA', '', '', '')
                """);

        List<AttendanceRecord> other = repository.findAll(
                AttendanceSpecifications.filtered(
                        java.time.LocalDate.of(2026, 9, 29),
                        java.time.LocalDate.of(2026, 9, 29),
                        null, null, null, true, null, null));

        assertThat(other).hasSize(1);
        assertThat(other.getFirst().getUserName()).isEqualTo("E90");
    }

    @Test
    void employeeStatsAggregateDistinctDatesAndNightHalts() {
        jdbcTemplate.update(
                "update dbo.Attendence set NightHalt = '1', ApprovedKilometers = '10.5' where _id = '1'");
        jdbcTemplate.update(
                "update dbo.Attendence set ApprovedKilometers = '4.5' where _id = '3'");
        jdbcTemplate.update(
                "update dbo.Attendence set ApprovedKilometers = '0.0' where _id = '5'");

        List<EmployeeStatsProjection> stats = repository.findEmployeeStats(
                "2026-09-28", "2026-09-29", PRESENT);
        Map<String, EmployeeStatsProjection> byUser = stats.stream()
                .collect(Collectors.toMap(EmployeeStatsProjection::getUserId, Function.identity()));

        assertThat(byUser.keySet()).containsExactlyInAnyOrder("E1", "E2", "E3", "E4");

        EmployeeStatsProjection e1 = byUser.get("E1");
        assertThat(e1.getPresentDays()).isEqualTo(1L);
        assertThat(e1.getFullDays()).isEqualTo(1L);
        assertThat(e1.getNightHalts()).isEqualTo(1L);
        assertThat(e1.getSquadName()).isEqualTo("Pune");

        assertThat(byUser.get("E3").getPresentDays()).isEqualTo(1L);
        assertThat(byUser.get("E3").getFullDays()).isEqualTo(0L);
        assertThat(byUser.get("E2").getPresentDays()).isEqualTo(0L);

        List<KilometresProjection> kilometres = repository.findTravelledKilometres(
                "2026-09-28", "2026-09-29");
        assertThat(kilometres).hasSize(3);
        assertThat(kilometres)
                .extracting(KilometresProjection::getKilometres)
                .containsExactlyInAnyOrder("10.5", "4.5", "0.0");
    }

    @Test
    void userDirectoryAggregatesDatesAndCountsPerEmployee() {
        List<UserDirectoryProjection> users = repository.findUserDirectory();
        Map<String, UserDirectoryProjection> byId = users.stream()
                .collect(Collectors.toMap(UserDirectoryProjection::getUserId, Function.identity()));

        assertThat(byId.keySet()).containsExactlyInAnyOrder("E1", "E2", "E3", "E4");

        UserDirectoryProjection e1 = byId.get("E1");
        assertThat(e1.getRecordCount()).isEqualTo(2L);
        assertThat(e1.getFirstDate()).isEqualTo("2026-09-29");
        assertThat(e1.getLastDate()).isEqualTo("2026-09-29");

        UserDirectoryProjection e3 = byId.get("E3");
        assertThat(e3.getEmployeeName()).isEqualTo("Ajay Patil");
        assertThat(e3.getUnitName()).isEqualTo("South Unit 1");
        assertThat(e3.getSquadName()).isEqualTo("Bhopal");
        assertThat(e3.getFirstDate()).isEqualTo("2026-09-28");
        assertThat(e3.getLastDate()).isEqualTo("2026-09-28");
        assertThat(e3.getRecordCount()).isEqualTo(1L);
    }

    @Test
    void nightHaltProjectionReturnsOnlyRowsInTheRequestedDateRange() {
        jdbcTemplate.update("update dbo.Attendence set NightHalt = '1' where _id in ('1', '2', '5')");
        jdbcTemplate.update("update dbo.Attendence set NightHalt = '0' where _id = '3'");

        List<NightHaltRecordProjection> rows = repository.findNightHaltRows(
                "2026-09-29", "2026-09-29");

        assertThat(rows).hasSize(4);
        assertThat(rows).extracting(NightHaltRecordProjection::getUserId)
                .containsExactly("E1", "E1", "E2", "E4");
        assertThat(rows.getFirst().getEmployeeName()).isEqualTo("Ravi Kumar");
        assertThat(rows.getFirst().getSquadName()).isEqualTo("Pune");
        assertThat(rows.getFirst().getTerritoryName()).isEqualTo("Shivajinagar");
        assertThat(rows.getFirst().getNightHalt()).isEqualTo("1");
        assertThat(rows.getLast().getNightHalt()).isNull();
    }

    private void insert(
            String id,
            String date,
            String status,
            String employeeId,
            String employeeName,
            String unitId,
            String unitName,
            String squadId,
            String squadName,
            String territoryId,
            String territoryName
    ) {
        jdbcTemplate.update(
                """
                insert into dbo.Attendence
                    (_id, Date, AttendenceStatus, PunchInTime, PunchOutTime, Duration,
                     UserName, UserFirstName, AttendenceLocalId,
                     L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, date, status,
                "2026-09-29T09:00:00.000", null, "00:00",
                employeeId, employeeName, "LOCAL-" + employeeId,
                "L1001", "INDIA", unitId, unitName, squadId, squadName,
                territoryId, territoryName, null, null
        );
    }
}
