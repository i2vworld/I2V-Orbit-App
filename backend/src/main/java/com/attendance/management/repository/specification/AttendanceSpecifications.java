package com.attendance.management.repository.specification;

import com.attendance.management.entity.AttendanceRecord;
import com.attendance.management.service.AttendanceStatusClassifier;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parameterized JPA Specification filters. Using the Criteria API means no
 * user-supplied text is ever concatenated into a query.
 */
public final class AttendanceSpecifications {

    private AttendanceSpecifications() {
    }

    public static Specification<AttendanceRecord> filtered(
            LocalDate startDate,
            LocalDate endDate,
            String unitId,
            String squadId,
            String territoryId,
            boolean blankHierarchy,
            String statusFilter,
            String search) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.between(
                    root.get("attendanceDate"),
                    startDate.toString(),
                    endDate.toString()));

            addEquals(predicates, cb, root.get("l2Id"), unitId);
            addEquals(predicates, cb, root.get("l3Id"), squadId);
            addEquals(predicates, cb, root.get("l4Id"), territoryId);

            if (blankHierarchy) {
                // Employees that cannot appear in the unit/squad hierarchy:
                // a blank unit id or a blank squad id.
                predicates.add(cb.or(
                        cb.isNull(root.get("l2Id")),
                        cb.equal(cb.trim(root.get("l2Id")), ""),
                        cb.isNull(root.get("l3Id")),
                        cb.equal(cb.trim(root.get("l3Id")), "")));
            }

            if (statusFilter != null) {
                if (AttendanceStatusClassifier.BLANK_STATUS_FILTER.equalsIgnoreCase(statusFilter)) {
                    predicates.add(cb.or(
                            cb.isNull(root.get("attendanceStatus")),
                            cb.equal(cb.trim(root.get("attendanceStatus")), "")));
                } else {
                    predicates.add(cb.equal(
                            cb.lower(cb.trim(root.get("attendanceStatus"))),
                            statusFilter.trim().toLowerCase(Locale.ROOT)));
                }
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLike(search.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("userName")), pattern, '\\'),
                        cb.like(cb.lower(root.get("userFirstName")), pattern, '\\'),
                        cb.like(cb.lower(root.get("attendanceLocalId")), pattern, '\\')));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static void addEquals(List<Predicate> predicates,
                                  jakarta.persistence.criteria.CriteriaBuilder cb,
                                  jakarta.persistence.criteria.Path<String> path,
                                  String value) {
        if (value != null && !value.isBlank()) {
            predicates.add(cb.equal(path, value.trim()));
        }
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
