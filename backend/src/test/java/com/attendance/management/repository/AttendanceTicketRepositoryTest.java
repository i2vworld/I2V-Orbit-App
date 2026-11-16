package com.attendance.management.repository;

import com.attendance.management.entity.AttendanceTicket;
import com.attendance.management.repository.specification.CorrectionSpecifications;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:tickets-repo;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DATE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AttendanceTicketRepositoryTest {

    @Autowired
    private AttendanceTicketRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void insertTickets() {
        insert("1", "Alpha", "North", "FOT 1", "Ravi Kumar", "E1",
                "Punch missing", "2026-09-01T00:00:00.000",
                "Sup", "Supervisor", "New");
        insert("2", "Alpha", "North", "FOT 2", "Sita Devi", "E2",
                "GPS issue", "2026-09-02T00:00:00.000",
                "Manager", "Manager Name", "Completed");
        insert("3", "Beta", "South", "FOT 3", "Ravi Kumar", "E1",
                "Leave correction", "2026-09-03T00:00:00.000",
                null, null, "New");
    }

    @Test
    void specificationFiltersByHierarchyRequesterReasonDateAndStatus() {
        List<AttendanceTicket> squadRows = repository.findAll(
                CorrectionSpecifications.filtered(
                        "alpha", null, null, null, null, null, null, null));
        assertThat(squadRows).hasSize(2);

        List<AttendanceTicket> requesterRows = repository.findAll(
                CorrectionSpecifications.filtered(
                        null, null, null, "ravi", null, null, null, "New"));
        assertThat(requesterRows).extracting(AttendanceTicket::getId)
                .containsExactlyInAnyOrder("1", "3");

        List<AttendanceTicket> reasonRows = repository.findAll(
                CorrectionSpecifications.filtered(
                        null, null, null, null, "gps", null, null, null));
        assertThat(reasonRows).extracting(AttendanceTicket::getId).containsExactly("2");

        List<AttendanceTicket> dateRows = repository.findAll(
                CorrectionSpecifications.filtered(
                        null, null, null, null, null,
                        LocalDate.of(2026, 9, 2), null, "completed"));
        assertThat(dateRows).extracting(AttendanceTicket::getId).containsExactly("2");

        List<AttendanceTicket> approvedRows = repository.findAll(
                CorrectionSpecifications.filtered(
                        null, null, null, null, null, null, "supervisor", null));
        assertThat(approvedRows).extracting(AttendanceTicket::getId).containsExactly("1");
    }

    @Test
    void distinctFilterOptionsComeFromTheTicketTable() {
        assertThat(repository.findDistinctSquadNames()).containsExactly("Alpha", "Beta");
        assertThat(repository.findDistinctTerritoryNames()).containsExactly("North", "South");
        assertThat(repository.findDistinctFotNames())
                .containsExactly("FOT 1", "FOT 2", "FOT 3");
    }

    private void insert(
            String id,
            String squad,
            String territory,
            String fot,
            String requesterName,
            String requesterId,
            String reason,
            String correctionDate,
            String approvedById,
            String approvedByName,
            String status) {
        jdbcTemplate.update(
                """
                insert into dbo.AttendenceTickets
                    (_id, ApprovedBy, ApprovedByFirstName, CreatedDate, Date,
                     L2Id, L2Name, L3Id, L3Name, L4Id, L4Name, L5Id, L5Name,
                     Problem, Status, UserName, UserFirstName)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, approvedById, approvedByName,
                correctionDate, correctionDate,
                "L2002", "West 1", "L3001", squad,
                "L4001", territory, "L5001", fot,
                reason, status, requesterId, requesterName);
    }
}
