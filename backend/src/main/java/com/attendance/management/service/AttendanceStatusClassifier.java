package com.attendance.management.service;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Classifies the status values that actually exist in dbo.Attendence:
 * FullDay, Present, Absent, HalfDay, StartedWork and NULL.
 *
 * NULL / blank is "Not marked". Any status we do not recognise stays
 * UNKNOWN; it is never silently counted as Present or Absent.
 */
@Component
public class AttendanceStatusClassifier {

    /** Special value used by the API for the "no status" filter. */
    public static final String BLANK_STATUS_FILTER = "__BLANK__";

    public enum Category {
        PRESENT,
        HALF_DAY,
        IN_PROGRESS,
        ABSENT,
        NOT_MARKED,
        UNKNOWN;

        public String code() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean countsAsPresent() {
            return this == PRESENT || this == HALF_DAY || this == IN_PROGRESS;
        }
    }

    public Category categorize(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return Category.NOT_MARKED;
        }
        return switch (rawStatus.trim().toLowerCase(Locale.ROOT)) {
            case "fullday", "present" -> Category.PRESENT;
            case "halfday" -> Category.HALF_DAY;
            case "startedwork" -> Category.IN_PROGRESS;
            case "absent" -> Category.ABSENT;
            default -> Category.UNKNOWN;
        };
    }

    public String label(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return "Not marked";
        }
        return rawStatus.trim();
    }

    /** Lower-case values used by the aggregate JPQL queries. */
    public List<String> presentStatusesLower() {
        return List.of("fullday", "present", "halfday", "startedwork");
    }

    public String absentStatusLower() {
        return "absent";
    }

    public String halfDayStatusLower() {
        return "halfday";
    }

    public String inProgressStatusLower() {
        return "startedwork";
    }
}
