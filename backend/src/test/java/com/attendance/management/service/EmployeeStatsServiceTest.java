package com.attendance.management.service;

import com.attendance.management.dto.EmployeeStatsDto;
import com.attendance.management.dto.EmployeeStatsPageDto;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.projection.EmployeeStatsProjection;
import com.attendance.management.repository.projection.KilometresProjection;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmployeeStatsServiceTest {

    private final AttendanceRepository repository = mock(AttendanceRepository.class);
    private final AttendanceStatusClassifier classifier = new AttendanceStatusClassifier();
    private final EmployeeStatsService service =
            new EmployeeStatsService(repository, classifier);

    @Test
    void aggregatesEmployeesSortedByUserIdWithPeriodTotals() {
        when(repository.findEmployeeStats(
                "2026-09-01", "2026-09-30", classifier.presentStatusesLower()))
                .thenReturn(List.of(
                        stats("1WZ020", "Zeta Kumar", 12L, 9L, 3L),
                        stats("1WZ010", "Alpha Kumar", 4L, 4L, 0L)));
        when(repository.findTravelledKilometres("2026-09-01", "2026-09-30"))
                .thenReturn(List.of(
                        kilometres("1WZ010", "10.5"),
                        kilometres("1WZ010", "not a number"),
                        kilometres("1WZ020", "100,5")));

        EmployeeStatsPageDto page = service.getEmployeeStats(
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30));

        // 1 September 2026 is a Monday: Sundays fall on 6, 13, 20 and 27.
        assertThat(page.periodDays()).isEqualTo(30);
        assertThat(page.sundays()).isEqualTo(4);
        assertThat(page.employeeCount()).isEqualTo(2);
        assertThat(page.nightHalts()).isEqualTo(3);

        assertThat(page.employees())
                .extracting(EmployeeStatsDto::userId)
                .containsExactly("1WZ010", "1WZ020");

        EmployeeStatsDto first = page.employees().getFirst();
        assertThat(first.employeeName()).isEqualTo("Alpha Kumar");
        assertThat(first.presentDays()).isEqualTo(4);
        assertThat(first.fullDays()).isEqualTo(4);
        assertThat(first.travelledKms()).isEqualTo(10.5);

        EmployeeStatsDto second = page.employees().get(1);
        assertThat(second.presentDays()).isEqualTo(12);
        assertThat(second.nightHalts()).isEqualTo(3);
        assertThat(second.travelledKms()).isEqualTo(100.5);
    }

    @Test
    void missingDatesDefaultToTheLatestAttendanceDate() {
        when(repository.findLatestDate()).thenReturn("2026-09-29");
        when(repository.findEmployeeStats(
                "2026-09-29", "2026-09-29", classifier.presentStatusesLower()))
                .thenReturn(List.of());
        when(repository.findTravelledKilometres("2026-09-29", "2026-09-29"))
                .thenReturn(List.of());

        EmployeeStatsPageDto page = service.getEmployeeStats(null, null);

        assertThat(page.startDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(page.endDate()).isEqualTo(LocalDate.of(2026, 9, 29));
        assertThat(page.periodDays()).isEqualTo(1);
        assertThat(page.sundays()).isZero();
        assertThat(page.employees()).isEmpty();
    }

    @Test
    void rangeLongerThanTheCapIsRejected() {
        assertThatThrownBy(() -> service.getEmployeeStats(
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 6, 1)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("92 days");
    }

    @Test
    void startDateAfterEndDateIsRejected() {
        assertThatThrownBy(() -> service.getEmployeeStats(
                LocalDate.of(2026, 9, 30),
                LocalDate.of(2026, 9, 29)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("startDate");
    }

    private EmployeeStatsProjection stats(
            String userId,
            String employeeName,
            Long presentDays,
            Long fullDays,
            Long nightHalts
    ) {
        return new Stats(userId, employeeName, presentDays, fullDays, nightHalts);
    }

    private KilometresProjection kilometres(String userId, String value) {
        return new Kilometres(userId, value);
    }

    private record Stats(
            String userId,
            String employeeName,
            Long presentDays,
            Long fullDays,
            Long nightHalts
    ) implements EmployeeStatsProjection {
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
            return null;
        }

        @Override
        public String getSquadName() {
            return null;
        }

        @Override
        public String getTerritoryName() {
            return null;
        }

        @Override
        public String getFotName() {
            return null;
        }

        @Override
        public String getCountryName() {
            return null;
        }

        @Override
        public Long getPresentDays() {
            return presentDays;
        }

        @Override
        public Long getFullDays() {
            return fullDays;
        }

        @Override
        public Long getNightHalts() {
            return nightHalts;
        }
    }

    private record Kilometres(String userId, String kilometres)
            implements KilometresProjection {
        @Override
        public String getUserId() {
            return userId;
        }

        @Override
        public String getKilometres() {
            return kilometres;
        }
    }
}
