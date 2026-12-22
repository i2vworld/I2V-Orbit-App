package com.attendance.management.repository.specification;

import com.attendance.management.entity.GeneralActivity;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Parameterized filters for the GeneralActivities table. Dynamic values are
 * bound through the Criteria API; nothing is concatenated into SQL.
 *
 * DateOfGeneralActivity is stored as ISO text ({@code yyyy-MM-dd'T'HH:mm...}),
 * so an inclusive [start, end] range becomes the lexicographic comparison
 * {@code start <= value < end + 1 day}.
 */
public final class ActivitySpecifications {

    private ActivitySpecifications() {
    }

    public static Specification<GeneralActivity> filtered(
            LocalDate startDate,
            LocalDate endDate,
            String unit,
            String squad,
            String territory,
            String fot,
            Collection<String> activityTypes) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(
                        root.get("dateOfGeneralActivity"), startDate.toString()));
            }
            if (endDate != null) {
                predicates.add(cb.lessThan(
                        root.get("dateOfGeneralActivity"),
                        endDate.plusDays(1).toString()));
            }

            addEquals(predicates, cb, root.get("unitName"), unit);
            addEquals(predicates, cb, root.get("squadName"), squad);
            addEquals(predicates, cb, root.get("territoryName"), territory);
            addEquals(predicates, cb, root.get("fotName"), fot);

            if (activityTypes != null && !activityTypes.isEmpty()) {
                List<String> canonicalKeys = activityTypes.stream()
                        .filter(value -> value != null && !value.isBlank())
                        .map(ActivitySpecifications::typeKey)
                        .filter(value -> !value.isEmpty())
                        .distinct()
                        .toList();
                if (!canonicalKeys.isEmpty()) {
                    Expression<String> normalised =
                            cb.lower(cb.trim(root.<String>get("activityValue")));
                    for (String character : List.of(" ", "/", "-", "_", ".", "&", "(", ")", ",")) {
                        normalised = cb.function(
                                "replace", String.class, normalised,
                                cb.literal(character), cb.literal(""));
                    }
                    List<Predicate> typePredicates = new ArrayList<>();
                    typePredicates.add(normalised.in(canonicalKeys));
                    if (canonicalKeys.contains("others")) {
                        typePredicates.add(cb.isNull(root.get("activityValue")));
                        typePredicates.add(cb.equal(cb.trim(root.get("activityValue")), ""));
                    }
                    predicates.add(cb.or(typePredicates.toArray(Predicate[]::new)));
                }
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** Mirrors ActivityService.typeKey: lower-case letters and digits only. */
    private static String typeKey(String value) {
        return value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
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
}
