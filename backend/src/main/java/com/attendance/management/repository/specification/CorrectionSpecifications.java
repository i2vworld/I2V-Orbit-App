package com.attendance.management.repository.specification;

import com.attendance.management.entity.AttendanceTicket;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parameterized filters for the correction-ticket table. Dynamic values are
 * bound through the Criteria API; nothing is concatenated into SQL.
 */
public final class CorrectionSpecifications {

    private CorrectionSpecifications() {
    }

    public static Specification<AttendanceTicket> filtered(
            String squad,
            String territory,
            String fot,
            String requestedBy,
            String reason,
            LocalDate correctionDate,
            String approvedBy,
            String status) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            addEquals(predicates, cb, root.get("squadName"), squad);
            addEquals(predicates, cb, root.get("territoryName"), territory);
            addEquals(predicates, cb, root.get("fotName"), fot);
            addEquals(predicates, cb, root.get("status"), status);

            addContainsAny(predicates, cb, requestedBy,
                    root.get("requesterName"), root.get("requesterId"));
            addContains(predicates, cb, root.get("reason"), reason);
            addContainsAny(predicates, cb, approvedBy,
                    root.get("approvedByName"), root.get("approvedById"));

            if (correctionDate != null) {
                predicates.add(cb.like(root.get("correctionDate"), correctionDate + "%"));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void addEquals(List<Predicate> predicates,
                                  CriteriaBuilder cb,
                                  Path<String> path,
                                  String value) {
        if (value != null && !value.isBlank()) {
            predicates.add(cb.equal(
                    cb.lower(cb.trim(path)),
                    value.trim().toLowerCase(Locale.ROOT)));
        }
    }

    private static void addContains(List<Predicate> predicates,
                                    CriteriaBuilder cb,
                                    Path<String> path,
                                    String value) {
        if (value != null && !value.isBlank()) {
            String pattern = "%" + escapeLike(value.trim().toLowerCase(Locale.ROOT)) + "%";
            predicates.add(cb.like(cb.lower(path), pattern, '\\'));
        }
    }

    @SafeVarargs
    private static void addContainsAny(List<Predicate> predicates,
                                       CriteriaBuilder cb,
                                       String value,
                                       Path<String>... paths) {
        if (value == null || value.isBlank()) {
            return;
        }
        String pattern = "%" + escapeLike(value.trim().toLowerCase(Locale.ROOT)) + "%";
        predicates.add(cb.or(java.util.Arrays.stream(paths)
                .map(path -> cb.like(cb.lower(path), pattern, '\\'))
                .toArray(Predicate[]::new)));
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
