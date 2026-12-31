package com.attendance.management.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Shared parsing/formatting for notification recency ordering. */
final class NotificationTime {

    static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter SOURCE_OFFSET =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
    private static final DateTimeFormatter SORT_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private NotificationTime() {
    }

    static Instant parse(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("0001-")) {
            return null;
        }
        try {
            return OffsetDateTime.parse(trimmed, SOURCE_OFFSET).toInstant();
        } catch (DateTimeParseException ignored) {
            // Try the remaining supported formats.
        }
        try {
            return OffsetDateTime.parse(trimmed).toInstant();
        } catch (DateTimeParseException ignored) {
            // Try the remaining supported formats.
        }
        try {
            return Instant.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            // Try local date/time fallbacks.
        }
        try {
            return LocalDateTime.parse(trimmed).atZone(DISPLAY_ZONE).toInstant();
        } catch (DateTimeParseException ignored) {
            // Fall through to a date-only value.
        }
        try {
            String datePart = trimmed.length() >= 10 ? trimmed.substring(0, 10) : trimmed;
            return LocalDate.parse(datePart).atStartOfDay(DISPLAY_ZONE).toInstant();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    static Instant fromLocalDateTime(LocalDateTime value) {
        return value == null ? null : value.atZone(DISPLAY_ZONE).toInstant();
    }

    static String format(Instant value) {
        return value == null ? null : SORT_FORMAT.format(value);
    }

    static LocalDate date(Instant value) {
        return value == null ? null : value.atZone(DISPLAY_ZONE).toLocalDate();
    }
}
