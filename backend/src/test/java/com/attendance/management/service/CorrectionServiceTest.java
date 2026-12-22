package com.attendance.management.service;

import com.attendance.management.dto.CorrectionDto;
import com.attendance.management.dto.CorrectionPageResponse;
import com.attendance.management.entity.AttendanceTicket;
import com.attendance.management.repository.AttendanceTicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CorrectionServiceTest {

    @Mock
    private AttendanceTicketRepository repository;

    private CorrectionService service;

    @BeforeEach
    void setUp() {
        service = new CorrectionService(repository);
    }

    @Test
    void correctionsExposeStatsOptionsAndMappedRows() {
        AttendanceTicket ticket = mock(AttendanceTicket.class);
        when(ticket.getId()).thenReturn("115203034882934152");
        when(ticket.getSquadName()).thenReturn("BHOPAL");
        when(ticket.getTerritoryName()).thenReturn("Harda");
        when(ticket.getFotName()).thenReturn("TIMARNI");
        when(ticket.getRequesterName()).thenReturn("Aman Jaiswal");
        when(ticket.getRequesterId()).thenReturn("1WZ149");
        when(ticket.getReason()).thenReturn("My phone was not working");
        when(ticket.getCorrectionDate()).thenReturn("2026-09-27T00:00:00.000");
        when(ticket.getCreatedDate()).thenReturn("2026-09-28T09:30:00.000+0000");
        when(ticket.getApprovedByName()).thenReturn("Pradeep");
        when(ticket.getApprovedById()).thenReturn("1WZ138");
        when(ticket.getStatus()).thenReturn("Completed");

        when(repository.count(ArgumentMatchers.<Specification<AttendanceTicket>>any()))
                .thenReturn(11_991L, 1_961L, 10_030L);
        when(repository.findAll(
                ArgumentMatchers.<Specification<AttendanceTicket>>any(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(
                        List.of(ticket),
                        PageRequest.of(0, 100),
                        11_991L));
        when(repository.findDistinctSquadNames()).thenReturn(List.of("BHOPAL"));
        when(repository.findDistinctTerritoryNames()).thenReturn(List.of("Harda"));
        when(repository.findDistinctFotNames()).thenReturn(List.of("TIMARNI"));

        CorrectionPageResponse response = service.getCorrections(
                null, null, null, null, null, null, null, null, 0, 100);

        assertThat(response.stats().total()).isEqualTo(11_991L);
        assertThat(response.stats().newCount()).isEqualTo(1_961L);
        assertThat(response.stats().completedCount()).isEqualTo(10_030L);
        assertThat(response.totalElements()).isEqualTo(11_991L);
        assertThat(response.options().squads()).containsExactly("BHOPAL");

        CorrectionDto row = response.content().getFirst();
        assertThat(row.correctionDate()).isEqualTo(LocalDate.of(2026, 9, 27));
        assertThat(row.createdDate()).isEqualTo(LocalDate.of(2026, 9, 28));
        assertThat(row.sortAt()).isEqualTo("2026-09-28T09:30:00.000Z");
        assertThat(row.requesterName()).isEqualTo("Aman Jaiswal");
        assertThat(row.approvedByName()).isEqualTo("Pradeep");
        assertThat(row.status()).isEqualTo("Completed");
    }

    @Test
    void filterOptionsAreCachedBetweenRequests() {
        when(repository.findDistinctSquadNames()).thenReturn(List.of("BHOPAL"));
        when(repository.findDistinctTerritoryNames()).thenReturn(List.of("Harda"));
        when(repository.findDistinctFotNames()).thenReturn(List.of("TIMARNI"));

        service.getOptions();
        service.getOptions();

        verify(repository).findDistinctSquadNames();
        verify(repository).findDistinctTerritoryNames();
        verify(repository).findDistinctFotNames();
    }
}
