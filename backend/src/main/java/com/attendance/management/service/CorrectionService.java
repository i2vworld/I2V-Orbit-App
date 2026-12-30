package com.attendance.management.service;

import com.attendance.management.dto.CorrectionDto;
import com.attendance.management.dto.CorrectionFilterOptionsDto;
import com.attendance.management.dto.CorrectionPageResponse;
import com.attendance.management.dto.CorrectionStatsDto;
import com.attendance.management.entity.AttendanceTicket;
import com.attendance.management.repository.AttendanceTicketRepository;
import com.attendance.management.repository.specification.CorrectionSpecifications;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceScopeFilter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CorrectionService {

    private static final int MAX_PAGE_SIZE = 200;
    private static final long OPTIONS_CACHE_TTL_MILLIS = 5 * 60 * 1000L;
    private static final String NEW_STATUS = "New";
    private static final String COMPLETED_STATUS = "Completed";

    private final AttendanceTicketRepository repository;
    private final Object optionsLock = new Object();
    private CorrectionFilterOptionsDto cachedOptions;
    private String cachedOptionsScope;
    private long cachedOptionsExpiresAt;

    public CorrectionService(AttendanceTicketRepository repository) {
        this.repository = repository;
    }

    public CorrectionPageResponse getCorrections(
            String squad,
            String territory,
            String fot,
            String requestedBy,
            String reason,
            LocalDate correctionDate,
            String approvedBy,
            String status,
            int page,
            int size) {

        WorkspaceScopeFilter.activateAttendanceCurrent();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        String normalizedSquad = blankToNull(squad);
        String normalizedTerritory = blankToNull(territory);
        String normalizedFot = blankToNull(fot);
        String normalizedRequestedBy = blankToNull(requestedBy);
        String normalizedReason = blankToNull(reason);
        String normalizedApprovedBy = blankToNull(approvedBy);
        String normalizedStatus = blankToNull(status);

        Specification<AttendanceTicket> base = CorrectionSpecifications.filtered(
                normalizedSquad,
                normalizedTerritory,
                normalizedFot,
                normalizedRequestedBy,
                normalizedReason,
                correctionDate,
                normalizedApprovedBy,
                null);

        CorrectionStatsDto stats = new CorrectionStatsDto(
                repository.count(base),
                repository.count(base.and(CorrectionSpecifications.filtered(
                        null, null, null, null, null, null, null, NEW_STATUS))),
                repository.count(base.and(CorrectionSpecifications.filtered(
                        null, null, null, null, null, null, null, COMPLETED_STATUS))));

        Specification<AttendanceTicket> filtered = base.and(CorrectionSpecifications.filtered(
                null, null, null, null, null, null, null, normalizedStatus));

        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(
                        Sort.Order.desc("correctionDate"),
                        Sort.Order.desc("createdDate"),
                        Sort.Order.desc("id")));

        Page<AttendanceTicket> result = repository.findAll(filtered, pageable);
        List<CorrectionDto> content = result.getContent().stream()
                .map(this::toDto)
                .toList();

        return new CorrectionPageResponse(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast(),
                stats,
                getOptions());
    }

    public CorrectionFilterOptionsDto getOptions() {
        WorkspaceScopeFilter.activateAttendanceCurrent();
        String scope = WorkspaceAccessContext.current().cacheKey();
        synchronized (optionsLock) {
            long now = System.currentTimeMillis();
            if (cachedOptions != null
                    && scope.equals(cachedOptionsScope)
                    && now < cachedOptionsExpiresAt) {
                return cachedOptions;
            }
            CorrectionFilterOptionsDto options = new CorrectionFilterOptionsDto(
                    repository.findDistinctSquadNames(),
                    repository.findDistinctTerritoryNames(),
                    repository.findDistinctFotNames());
            cachedOptions = options;
            cachedOptionsScope = scope;
            cachedOptionsExpiresAt = System.currentTimeMillis() + OPTIONS_CACHE_TTL_MILLIS;
            return options;
        }
    }

    private CorrectionDto toDto(AttendanceTicket ticket) {
        Instant created = NotificationTime.parse(ticket.getCreatedDate());
        LocalDate createdDate = NotificationTime.date(created);
        LocalDate correctionDate = parseDate(ticket.getCorrectionDate());
        String sortAt = created != null
                ? NotificationTime.format(created)
                : (correctionDate != null
                        ? NotificationTime.format(correctionDate.atStartOfDay(NotificationTime.DISPLAY_ZONE).toInstant())
                        : null);
        return new CorrectionDto(
                ticket.getId(),
                blankToNull(ticket.getSquadName()),
                blankToNull(ticket.getTerritoryName()),
                blankToNull(ticket.getFotName()),
                blankToNull(ticket.getRequesterName()),
                blankToNull(ticket.getRequesterId()),
                blankToNull(ticket.getReason()),
                correctionDate,
                blankToNull(ticket.getApprovedByName()),
                blankToNull(ticket.getApprovedById()),
                blankToNull(ticket.getStatus()),
                createdDate != null ? createdDate : correctionDate,
                sortAt);
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        String datePart = trimmed.length() >= 10 ? trimmed.substring(0, 10) : trimmed;
        try {
            return LocalDate.parse(datePart);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
