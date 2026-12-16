package com.attendance.management.service;

import com.attendance.management.dto.MobileFarmerMeetingDto;
import com.attendance.management.exception.InvalidFilterException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses and validates device-captured GPS and timestamp metadata submitted
 * alongside stamped activity photos. Coordinates are never accepted from form
 * fields and every photo must carry one complete, internally consistent record.
 */
public final class PhotoCaptureMetadataValidator {

    public static final double MAX_GPS_ACCURACY_METERS = 50.0;
    public static final long MAX_CAPTURE_GPS_GAP_MS = 120_000L;
    public static final long GPS_CLOCK_SKEW_MS = 5_000L;
    public static final int MAX_FUTURE_SKEW_SECONDS = 300;
    public static final int MIN_WATERMARK_VERSION = 1;
    public static final int MAX_ADDRESS_LENGTH = 500;

    private static final Set<String> ADDRESS_STATUSES = Set.of("RESOLVED", "UNAVAILABLE", "FAILED");
    private static final Set<String> MONTHS = Set.of(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec");
    private static final Pattern LOCAL_DATE = Pattern.compile("^(\\d{2}) ([A-Za-z]{3}) (\\d{4})$");
    private static final Pattern LOCAL_TIME = Pattern.compile(
            "^(\\d{2}):(\\d{2}) (AM|PM) ([A-Za-z0-9+:_-]{1,24})$");
    private static final Pattern UTC_OFFSET = Pattern.compile("^[+-](\\d{2}):(\\d{2})$");

    private PhotoCaptureMetadataValidator() {
    }

    public static List<MobileFarmerMeetingDto.PhotoCaptureMetadata> parseAndValidate(
            String rawMetadata,
            int expectedPhotoCount,
            ObjectMapper objectMapper,
            Instant now) {
        if (rawMetadata == null || rawMetadata.isBlank()) {
            throw new InvalidFilterException("Photo capture metadata is required for every photo.");
        }
        JsonNode root;
        try {
            root = objectMapper.readTree(rawMetadata);
        } catch (JsonProcessingException ex) {
            throw new InvalidFilterException("Photo capture metadata is not valid JSON.");
        }
        if (root == null || !root.isArray()) {
            throw new InvalidFilterException("Photo capture metadata must be a JSON array.");
        }
        if (root.size() != expectedPhotoCount) {
            throw new InvalidFilterException(
                    "Photo capture metadata must contain one entry for each photo.");
        }
        Instant effectiveNow = now == null ? Instant.now() : now;
        List<MobileFarmerMeetingDto.PhotoCaptureMetadata> records = new ArrayList<>();
        for (int index = 0; index < root.size(); index++) {
            JsonNode node = root.get(index);
            if (node == null || !node.isObject()) {
                throw new InvalidFilterException(
                        "Capture metadata for photo " + (index + 1) + " must be an object.");
            }
            records.add(validateEntry(node, index + 1, effectiveNow));
        }
        return records;
    }

    private static MobileFarmerMeetingDto.PhotoCaptureMetadata validateEntry(
            JsonNode node,
            int sequence,
            Instant now) {
        String label = "photo " + sequence;
        String capturedAtText = requiredText(node, "capturedAt", "Capture time is required for " + label + ".");
        String gpsAcquiredAtText = requiredText(node, "gpsAcquiredAt", "GPS acquisition time is required for " + label + ".");
        Instant capturedAt = parseInstant(capturedAtText, "Invalid capture time for " + label + ".");
        Instant gpsAcquiredAt = parseInstant(gpsAcquiredAtText, "Invalid GPS acquisition time for " + label + ".");
        Instant maxFuture = now.plusSeconds(MAX_FUTURE_SKEW_SECONDS);
        if (capturedAt.isAfter(maxFuture)) {
            throw new InvalidFilterException("Capture time cannot be in the future for " + label + ".");
        }
        if (gpsAcquiredAt.isAfter(maxFuture)) {
            throw new InvalidFilterException("GPS acquisition time cannot be in the future for " + label + ".");
        }
        long gpsGapMs = Duration.between(capturedAt, gpsAcquiredAt).toMillis();
        if (gpsGapMs < -GPS_CLOCK_SKEW_MS || gpsGapMs > MAX_CAPTURE_GPS_GAP_MS) {
            throw new InvalidFilterException(
                    "GPS acquisition time does not match the capture time for " + label + ".");
        }

        double latitude = requiredFiniteNumber(node, "latitude", "Latitude is required for " + label + ".");
        double longitude = requiredFiniteNumber(node, "longitude", "Longitude is required for " + label + ".");
        if (Math.abs(latitude) > 90.0 || Math.abs(longitude) > 180.0 || (latitude == 0.0 && longitude == 0.0)) {
            throw new InvalidFilterException("Invalid GPS coordinates for " + label + ".");
        }

        double accuracyMeters = requiredFiniteNumber(node, "accuracyMeters", "GPS accuracy is required for " + label + ".");
        if (accuracyMeters <= 0.0 || accuracyMeters > MAX_GPS_ACCURACY_METERS) {
            throw new InvalidFilterException(
                    "GPS accuracy must be greater than 0 and at most "
                            + (int) MAX_GPS_ACCURACY_METERS + " meters for " + label + ".");
        }

        String timeZone = requiredText(node, "timeZone", "Device timezone is required for " + label + ".");
        if (timeZone.length() > 80) {
            throw new InvalidFilterException("Device timezone is too long for " + label + ".");
        }
        int offsetMinutes = requiredInteger(node, "timeZoneOffsetMinutes", "Timezone offset is required for " + label + ".");
        if (offsetMinutes < -840 || offsetMinutes > 840) {
            throw new InvalidFilterException("Invalid timezone offset for " + label + ".");
        }
        String utcOffset = requiredText(node, "utcOffset", "UTC offset is required for " + label + ".");
        validateUtcOffset(utcOffset, label);
        if (!utcOffset.equals(formatUtcOffset(offsetMinutes))) {
            throw new InvalidFilterException("UTC offset does not match the timezone offset for " + label + ".");
        }

        String localDate = requiredText(node, "localDate", "Local capture date is required for " + label + ".");
        validateLocalDate(localDate, label);
        String localTime = requiredText(node, "localTime", "Local capture time is required for " + label + ".");
        validateLocalTime(localTime, label);

        String addressStatus = requiredText(node, "addressStatus", "Address status is required for " + label + ".")
                .toUpperCase(Locale.ROOT);
        if (!ADDRESS_STATUSES.contains(addressStatus)) {
            throw new InvalidFilterException("Invalid address status for " + label + ".");
        }
        String address = optionalText(node, "address", "Invalid address for " + label + ".");
        if (address != null && address.length() > MAX_ADDRESS_LENGTH) {
            throw new InvalidFilterException("Address is too long for " + label + ".");
        }
        if ("RESOLVED".equals(addressStatus)) {
            if (address == null) {
                throw new InvalidFilterException("Resolved address is required for " + label + ".");
            }
        } else {
            address = null;
        }

        String geocodedAtText = optionalText(node, "geocodedAt", "Invalid geocode time for " + label + ".");
        if (geocodedAtText != null) {
            Instant geocodedAt = parseInstant(geocodedAtText, "Invalid geocode time for " + label + ".");
            if (geocodedAt.isAfter(maxFuture)) {
                throw new InvalidFilterException("Geocode time cannot be in the future for " + label + ".");
            }
        } else if ("RESOLVED".equals(addressStatus)) {
            throw new InvalidFilterException("Geocode time is required for a resolved address on " + label + ".");
        }

        JsonNode mockedNode = node.get("locationMocked");
        if (mockedNode == null || !mockedNode.isBoolean()) {
            throw new InvalidFilterException("Mock location status is required for " + label + ".");
        }
        if (mockedNode.asBoolean()) {
            throw new InvalidFilterException("Mock location is not accepted for " + label + ".");
        }

        int watermarkVersion = requiredInteger(
                node, "watermarkVersion", "Watermark version is required for " + label + ".");
        if (watermarkVersion < MIN_WATERMARK_VERSION) {
            throw new InvalidFilterException("Invalid watermark version for " + label + ".");
        }

        return new MobileFarmerMeetingDto.PhotoCaptureMetadata(
                capturedAtText,
                gpsAcquiredAtText,
                latitude,
                longitude,
                accuracyMeters,
                timeZone,
                offsetMinutes,
                utcOffset,
                localDate,
                localTime,
                address,
                addressStatus,
                geocodedAtText,
                false,
                watermarkVersion);
    }

    private static String requiredText(JsonNode node, String field, String missingMessage) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isTextual()) {
            throw new InvalidFilterException(missingMessage);
        }
        String text = value.asText().trim();
        if (text.isEmpty()) {
            throw new InvalidFilterException(missingMessage);
        }
        return text;
    }

    private static String optionalText(JsonNode node, String field, String invalidMessage) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw new InvalidFilterException(invalidMessage);
        }
        String text = value.asText().trim();
        return text.isEmpty() ? null : text;
    }

    private static double requiredFiniteNumber(JsonNode node, String field, String missingMessage) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isNumber()) {
            throw new InvalidFilterException(missingMessage);
        }
        double number = value.asDouble();
        if (!Double.isFinite(number)) {
            throw new InvalidFilterException(missingMessage);
        }
        return number;
    }

    private static int requiredInteger(JsonNode node, String field, String missingMessage) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || !value.isIntegralNumber()) {
            throw new InvalidFilterException(missingMessage);
        }
        return value.asInt();
    }

    private static Instant parseInstant(String value, String message) {
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ex) {
            throw new InvalidFilterException(message);
        }
    }

    private static void validateUtcOffset(String value, String label) {
        Matcher matcher = UTC_OFFSET.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidFilterException("Invalid UTC offset for " + label + ".");
        }
        int hours = Integer.parseInt(matcher.group(1));
        int minutes = Integer.parseInt(matcher.group(2));
        if (hours > 14 || minutes > 59) {
            throw new InvalidFilterException("Invalid UTC offset for " + label + ".");
        }
    }

    private static void validateLocalDate(String value, String label) {
        Matcher matcher = LOCAL_DATE.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidFilterException("Invalid local capture date for " + label + ".");
        }
        int day = Integer.parseInt(matcher.group(1));
        String month = matcher.group(2);
        String normalizedMonth = Character.toUpperCase(month.charAt(0))
                + month.substring(1).toLowerCase(Locale.ROOT);
        if (day < 1 || day > 31 || !MONTHS.contains(normalizedMonth)) {
            throw new InvalidFilterException("Invalid local capture date for " + label + ".");
        }
    }

    private static void validateLocalTime(String value, String label) {
        Matcher matcher = LOCAL_TIME.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidFilterException("Invalid local capture time for " + label + ".");
        }
        int hour = Integer.parseInt(matcher.group(1));
        int minute = Integer.parseInt(matcher.group(2));
        if (hour < 1 || hour > 12 || minute > 59) {
            throw new InvalidFilterException("Invalid local capture time for " + label + ".");
        }
    }

    private static String formatUtcOffset(int offsetMinutes) {
        String sign = offsetMinutes >= 0 ? "+" : "-";
        int absolute = Math.abs(offsetMinutes);
        return String.format(Locale.ROOT, "%s%02d:%02d", sign, absolute / 60, absolute % 60);
    }
}
