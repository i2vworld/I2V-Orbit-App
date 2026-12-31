package com.attendance.management.repository;

import com.attendance.management.entity.LeaveRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leaves-repo;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DATE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LeaveRepositoryTest {

    @Autowired
    private LeaveRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void insertLeaves() {
        insert("1", "U1", "Alice", "Field Officer", "South", "Alpha", "North",
                "FOT 1", "28-09-2026", "29-09-2026", "Casual Leave",
                "M1", "Manager One", "1", "2026-09-28T04:00:00.000+0000",
                "2026-09-27T02:00:00.000+0000", "Family function", "");
        insert("2", "U2", "Bob", "Supervisor", "West", "Beta", "West Town",
                "FOT 2", "01-10-2026", "01-10-2026", "Vacation",
                null, null, "0", "2026-10-01T04:00:00.000+0000",
                "0001-01-01T00:00:00.000+0000", "Personal work", "");
    }

    @Test
    void mapsTheLegacyLeaveColumnsAndStatusCodes() {
        List<LeaveRecord> rows = repository.findAll();

        assertThat(rows).hasSize(2);
        LeaveRecord leave = rows.stream()
                .filter(row -> row.getId().equals("1"))
                .findFirst()
                .orElseThrow();
        assertThat(leave.getUserId()).isEqualTo("U1");
        assertThat(leave.getEmployeeName()).isEqualTo("Alice");
        assertThat(leave.getRoleName()).isEqualTo("Field Officer");
        assertThat(leave.getUnitName()).isEqualTo("South");
        assertThat(leave.getSquadName()).isEqualTo("Alpha");
        assertThat(leave.getTerritoryName()).isEqualTo("North");
        assertThat(leave.getFotName()).isEqualTo("FOT 1");
        assertThat(leave.getFromDate()).isEqualTo("28-09-2026");
        assertThat(leave.getToDate()).isEqualTo("29-09-2026");
        assertThat(leave.getPurpose()).isEqualTo("Casual Leave");
        assertThat(leave.getApprovedById()).isEqualTo("M1");
        assertThat(leave.getApprovedByName()).isEqualTo("Manager One");
        assertThat(leave.getStatusCode()).isEqualTo("1");
        assertThat(leave.getCreatedDate()).isEqualTo("2026-09-28T04:00:00.000+0000");
        assertThat(leave.getApprovedDate()).isEqualTo("2026-09-27T02:00:00.000+0000");
        assertThat(leave.getRemarks()).isEqualTo("Family function");
    }

    private void insert(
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
            String createdDate,
            String approvedDate,
            String remarks,
            String approvalRemarks) {
        jdbcTemplate.update(
                """
                insert into dbo.Leaves
                    (_id, UserName, UserFirstName, RoleName, L2Name, L3Name, L4Name,
                     L5Name, FromDate, ToDate, LeavePurpose, ApprovedBy,
                     ApprovedFirstName, LeaveStatus, CreatedDate, ApprovedDate, Remarks,
                     ApprovalRemarks)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, userId, employeeName, role, unit, squad, territory, fot,
                fromDate, toDate, purpose, approvedById, approvedByName, statusCode,
                createdDate, approvedDate, remarks, approvalRemarks);
    }
}
