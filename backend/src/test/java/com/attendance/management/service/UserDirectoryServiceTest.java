package com.attendance.management.service;

import com.attendance.management.dto.UserRowDto;
import com.attendance.management.repository.AttendanceRepository;
import com.attendance.management.repository.projection.UserDirectoryProjection;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserDirectoryServiceTest {

    private final AttendanceRepository repository = mock(AttendanceRepository.class);
    private final UserDirectoryService service = new UserDirectoryService(repository);

    @Test
    void mapsAndSortsEmployeesByUserId() {
        when(repository.findUserDirectory()).thenReturn(List.of(
                user("1WZ020", "Zeta Kumar", "INDIA", "West 2", "Nagpur",
                        "2026-01-05", "2026-09-28", 120L),
                user("1WZ010", " ", "INDIA", null, null, "bad-date", null, null),
                user(null, "No id", "INDIA", "West 1", "Pune",
                        "2026-02-01", "2026-09-29", 10L)));

        List<UserRowDto> users = service.getUsers();

        assertThat(users).hasSize(2);
        assertThat(users).extracting(UserRowDto::userId).containsExactly("1WZ010", "1WZ020");

        UserRowDto zeta = users.get(1);
        assertThat(zeta.employeeName()).isEqualTo("Zeta Kumar");
        assertThat(zeta.countryName()).isEqualTo("INDIA");
        assertThat(zeta.unitName()).isEqualTo("West 2");
        assertThat(zeta.squadName()).isEqualTo("Nagpur");
        assertThat(zeta.firstDate()).isEqualTo(LocalDate.of(2026, 1, 5));
        assertThat(zeta.lastDate()).isEqualTo(LocalDate.of(2026, 9, 28));
        assertThat(zeta.recordCount()).isEqualTo(120);

        UserRowDto blank = users.get(0);
        assertThat(blank.employeeName()).isEqualTo("1WZ010");
        assertThat(blank.unitName()).isNull();
        assertThat(blank.firstDate()).isNull();
        assertThat(blank.recordCount()).isZero();
    }

    @Test
    void aggregatesAreCachedBetweenCalls() {
        when(repository.findUserDirectory()).thenReturn(List.of(
                user("1WZ013", "Ravi Kumar", "INDIA", "West 1", "Nashik",
                        "2026-09-01", "2026-09-29", 5L)));

        service.getUsers();
        service.getUsers();

        verify(repository, times(1)).findUserDirectory();
    }

    private UserDirectoryProjection user(
            String userId,
            String employeeName,
            String countryName,
            String unitName,
            String squadName,
            String firstDate,
            String lastDate,
            Long recordCount
    ) {
        return new UserRow(
                userId, employeeName, countryName, unitName,
                squadName, firstDate, lastDate, recordCount);
    }

    private record UserRow(
            String userId,
            String employeeName,
            String countryName,
            String unitName,
            String squadName,
            String firstDate,
            String lastDate,
            Long recordCount
    ) implements UserDirectoryProjection {
        @Override
        public String getUserId() {
            return userId;
        }

        @Override
        public String getEmployeeName() {
            return employeeName;
        }

        @Override
        public String getCountryName() {
            return countryName;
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
        public String getFirstDate() {
            return firstDate;
        }

        @Override
        public String getLastDate() {
            return lastDate;
        }

        @Override
        public Long getRecordCount() {
            return recordCount;
        }
    }
}
