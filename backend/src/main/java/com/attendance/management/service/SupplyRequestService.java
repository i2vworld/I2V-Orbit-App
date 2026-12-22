package com.attendance.management.service;

import com.attendance.management.dto.CreateSupplyRequestRequest;
import com.attendance.management.dto.SupplyRequestDto;
import com.attendance.management.entity.SupplyRequest;
import com.attendance.management.repository.SupplyRequestRepository;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

/** Read/write service for the HO Supplies request list. */
@Service
@Transactional(readOnly = true)
public class SupplyRequestService {

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Sort NEWEST_FIRST = Sort.by(
            Sort.Order.desc("requestDate"),
            Sort.Order.desc("createdAt"),
            Sort.Order.desc("id"));

    private final SupplyRequestRepository repository;

    public SupplyRequestService(SupplyRequestRepository repository) {
        this.repository = repository;
    }

    public List<SupplyRequestDto> list(String search) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        String needle = normalize(search);
        return repository.findAll(NEWEST_FIRST).stream()
                .filter(row -> access.allEmployees() || access.canView(row.getRequestedBy()))
                .filter(row -> needle == null || containsAny(needle,
                        row.getSquad(), row.getSuppliesType(), row.getBrand()))
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public SupplyRequestDto create(CreateSupplyRequestRequest request, String requestedBy) {
        SupplyRequest entity = new SupplyRequest();
        entity.setRequestDate(request.requestDate());
        entity.setSquad(required(request.squad(), "Squad"));
        entity.setSuppliesType(required(request.suppliesType(), "Supplies type"));
        entity.setBrand(normalize(request.brand()));
        entity.setTotalQty(request.totalQty());
        entity.setStatus("Pending");
        entity.setRequestedBy(normalize(requestedBy));
        entity.setCreatedAt(LocalDateTime.now(DISPLAY_ZONE));
        return toDto(repository.save(entity));
    }

    private SupplyRequestDto toDto(SupplyRequest row) {
        return new SupplyRequestDto(
                row.getId(),
                row.getRequestDate(),
                row.getSquad(),
                row.getSuppliesType(),
                row.getBrand(),
                row.getTotalQty(),
                row.getStatus(),
                row.getRequestedBy());
    }

    private static String required(String value, String label) {
        String normalized = normalize(value);
        if (normalized == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " is required.");
        }
        return normalized;
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean containsAny(String needle, String... values) {
        String lower = needle.toLowerCase(Locale.ROOT);
        for (String value : values) {
            if (value != null && value.toLowerCase(Locale.ROOT).contains(lower)) {
                return true;
            }
        }
        return false;
    }
}
