package com.attendance.management.service;

import com.attendance.management.dto.NightHaltPageResponse;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.UserDetailsRepository;
import com.attendance.management.repository.projection.NightHaltRecordProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NightHaltServiceTest {

    private static final LocalDate START = LocalDate.of(2026, 9, 28);
    private static final LocalDate END = LocalDate.of(2026, 10, 4);

    @Mock
    private AttendanceRepository repository;

    @Mock
    private UserDetailsRepository userDetailsRepository;

    private NightHaltService service;

    @BeforeEach
    void setUp() {
        service = new NightHaltService(repository, userDetailsRepository);
    }

    @Test
    void nightHaltsAggregateDistinctDatesPerEmployee() {
        when(repository.findNightHaltRows("2026-09-28", "2026-10-04")).thenReturn(List.of(
                row("E1", "Ravi Kumar", "West 1", "Squad A", "Territory X", "FOT 1",
                        "2026-09-28", "1"),
                row("E1", "Ravi Kumar", "West 1", "Squad A", "Territory X", "FOT 1",
                        "2026-09-29", "1"),
                row("E1", "Ravi Kumar", "West 1", "Squad A", "Territory X", "FOT 1",
                        "2026-09-30", "0"),
                row("E2", "Sita Devi", "West 1", "Squad A", "Territory Y", "FOT 1",
                        "2026-09-28", "1"),
                row("E3", "Ajay Patil", "West 1", "Squad B", "Territory Z", "FOT 2",
                        "2026-10-01", "")));

        NightHaltPageResponse response = service.getNightHalts(
                null, null, null, null, null, START, END, 0, 25);

        assertThat(response.totalElements()).isEqualTo(3);
        assertThat(response.employeesWithHalts()).isEqualTo(2);
        assertThat(response.totalHaltDays()).isEqualTo(3);
        assertThat(response.content()).extracting(row -> row.userId())
                .containsExactly("E1", "E2", "E3");
        assertThat(response.content().getFirst().nightHaltDays()).isEqualTo(2);
        assertThat(response.content().getFirst().haltDates())
                .containsExactly(LocalDate.of(2026, 9, 28), LocalDate.of(2026, 9, 29));
        assertThat(response.options().squads()).containsExactly("Squad A", "Squad B");
        assertThat(response.options().territories())
                .containsExactly("Territory X", "Territory Y", "Territory Z");
    }

    @Test
    void nightHaltsSupportPartialEmployeeAndHierarchyFilters() {
        when(repository.findNightHaltRows("2026-09-28", "2026-10-04")).thenReturn(List.of(
                row("E1", "Ravi Kumar", "West 1", "Squad A", "Territory X", "FOT 1",
                        "2026-09-28", "1"),
                row("E2", "Sita Devi", "West 1", "Squad A", "Territory Y", "FOT 1",
                        "2026-09-28", "1")));

        NightHaltPageResponse response = service.getNightHalts(
                "squad a", "territory x", null, null, "ravi", START, END, 0, 25);

        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content().getFirst().userId()).isEqualTo("E1");
    }

    @Test
    void nightHaltRangeCannotExceedSixtyTwoDays() {
        assertThatThrownBy(() -> service.getNightHalts(
                null, null, null, null, null,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 6, 1),
                0,
                25))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("62 days");
    }

    private NightHaltRecordProjection row(
            String userId,
            String employeeName,
            String unitName,
            String squadName,
            String territoryName,
            String fotName,
            String attendanceDate,
            String nightHalt) {
        return new Row(
                userId,
                employeeName,
                unitName,
                squadName,
                territoryName,
                fotName,
                attendanceDate,
                nightHalt);
    }

    private record Row(
            String userId,
            String employeeName,
            String unitName,
            String squadName,
            String territoryName,
            String fotName,
            String attendanceDate,
            String nightHalt) implements NightHaltRecordProjection {

        @Override
        public String getUserId() {
            return userId;
        }

        @Override
        public String getEmployeeName() {
            return employeeName;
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

        @Override
        public String getAttendanceDate() {
            return attendanceDate;
        }

        @Override
        public String getNightHalt() {
            return nightHalt;
        }
    }
}
