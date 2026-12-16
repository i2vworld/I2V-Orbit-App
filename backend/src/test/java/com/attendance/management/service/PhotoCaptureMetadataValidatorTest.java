package com.attendance.management.service;

import com.attendance.management.dto.MobileFarmerMeetingDto;
import com.attendance.management.exception.InvalidFilterException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhotoCaptureMetadataValidatorTest {

    private static final Instant NOW = Instant.parse("2026-12-16T09:20:00Z");
    private static final Instant CAPTURED = Instant.parse("2026-12-16T09:15:00Z");
    private static final Instant GPS_AT = Instant.parse("2026-12-16T09:15:04Z");
    private final ObjectMapper mapper = new ObjectMapper();

    private ObjectNode validEntry() {
        ObjectNode node = mapper.createObjectNode();
        node.put("capturedAt", CAPTURED.toString());
        node.put("gpsAcquiredAt", GPS_AT.toString());
        node.put("latitude", 18.5089);
        node.put("longitude", 73.9260);
        node.put("accuracyMeters", 12.5);
        node.put("timeZone", "Asia/Kolkata");
        node.put("timeZoneOffsetMinutes", 330);
        node.put("utcOffset", "+05:30");
        node.put("localDate", "16 Dec 2026");
        node.put("localTime", "02:45 PM IST");
        node.put("address", "Akluj, Solapur, Maharashtra, India");
        node.put("addressStatus", "RESOLVED");
        node.put("geocodedAt", "2026-12-16T09:15:05Z");
        node.put("locationMocked", false);
        node.put("watermarkVersion", 1);
        return node;
    }

    private String arrayWith(ObjectNode entry) {
        ArrayNode array = mapper.createArrayNode();
        array.add(entry);
        return array.toString();
    }

    private List<MobileFarmerMeetingDto.PhotoCaptureMetadata> validate(String raw, int count) {
        return PhotoCaptureMetadataValidator.parseAndValidate(raw, count, mapper, NOW);
    }

    @Test
    void acceptsValidResolvedLocationMetadata() {
        List<MobileFarmerMeetingDto.PhotoCaptureMetadata> result = validate(arrayWith(validEntry()), 1);
        assertEquals(1, result.size());
        MobileFarmerMeetingDto.PhotoCaptureMetadata capture = result.get(0);
        assertEquals(18.5089, capture.latitude());
        assertEquals(73.9260, capture.longitude());
        assertEquals(12.5, capture.accuracyMeters());
        assertEquals("RESOLVED", capture.addressStatus());
        assertEquals("Akluj, Solapur, Maharashtra, India", capture.address());
        assertFalse(capture.locationMocked());
    }

    @Test
    void acceptsValidMetadataWhenReverseGeocodingFailed() {
        ObjectNode node = validEntry();
        node.putNull("address");
        node.put("addressStatus", "FAILED");
        node.putNull("geocodedAt");

        MobileFarmerMeetingDto.PhotoCaptureMetadata capture = validate(arrayWith(node), 1).get(0);
        assertEquals("FAILED", capture.addressStatus());
        assertNull(capture.address());
        assertNull(capture.geocodedAt());
        assertEquals(18.5089, capture.latitude());
        assertEquals(73.9260, capture.longitude());
    }

    @Test
    void normalizesAddressAwayWhenStatusIsNotResolved() {
        ObjectNode node = validEntry();
        node.put("addressStatus", "UNAVAILABLE");
        node.put("address", "Should not be stored");
        node.putNull("geocodedAt");

        MobileFarmerMeetingDto.PhotoCaptureMetadata capture = validate(arrayWith(node), 1).get(0);
        assertEquals("UNAVAILABLE", capture.addressStatus());
        assertNull(capture.address());
    }

    @Test
    void rejectsMissingOrMismatchedMetadataCount() {
        InvalidFilterException missing = assertThrows(
                InvalidFilterException.class, () -> validate(null, 1));
        assertTrue(missing.getMessage().contains("required"));

        ArrayNode two = mapper.createArrayNode();
        two.add(validEntry());
        InvalidFilterException mismatch = assertThrows(
                InvalidFilterException.class, () -> validate(two.toString(), 2));
        assertTrue(mismatch.getMessage().contains("one entry for each photo"));
    }

    @Test
    void rejectsInvalidCoordinates() {
        ObjectNode zero = validEntry();
        zero.put("latitude", 0.0);
        zero.put("longitude", 0.0);
        InvalidFilterException zeroError = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(zero), 1));
        assertTrue(zeroError.getMessage().contains("Invalid GPS coordinates"));

        ObjectNode outOfRange = validEntry();
        outOfRange.put("longitude", 181.0);
        InvalidFilterException rangeError = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(outOfRange), 1));
        assertTrue(rangeError.getMessage().contains("Invalid GPS coordinates"));
    }

    @Test
    void rejectsInsufficientOrMissingAccuracy() {
        ObjectNode tooWide = validEntry();
        tooWide.put("accuracyMeters", 51.0);
        InvalidFilterException error = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(tooWide), 1));
        assertTrue(error.getMessage().contains("at most 50 meters"));

        ObjectNode zero = validEntry();
        zero.put("accuracyMeters", 0.0);
        assertThrows(InvalidFilterException.class, () -> validate(arrayWith(zero), 1));
    }

    @Test
    void rejectsMockedLocation() {
        ObjectNode node = validEntry();
        node.put("locationMocked", true);
        InvalidFilterException error = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(node), 1));
        assertTrue(error.getMessage().contains("Mock location is not accepted"));
    }

    @Test
    void rejectsGpsTimeThatDoesNotMatchCaptureTime() {
        ObjectNode stale = validEntry();
        stale.put("gpsAcquiredAt", CAPTURED.plusSeconds(121).toString());
        InvalidFilterException later = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(stale), 1));
        assertTrue(later.getMessage().contains("does not match the capture time"));

        ObjectNode older = validEntry();
        older.put("gpsAcquiredAt", CAPTURED.minusSeconds(6).toString());
        InvalidFilterException earlier = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(older), 1));
        assertTrue(earlier.getMessage().contains("does not match the capture time"));
    }

    @Test
    void rejectsFutureCaptureTime() {
        ObjectNode future = validEntry();
        future.put("capturedAt", NOW.plusSeconds(301).toString());
        future.put("gpsAcquiredAt", NOW.plusSeconds(302).toString());
        InvalidFilterException error = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(future), 1));
        assertTrue(error.getMessage().contains("future"));
    }

    @Test
    void rejectsResolvedAddressWithoutAddressOrGeocodeTime() {
        ObjectNode noAddress = validEntry();
        noAddress.putNull("address");
        InvalidFilterException addressError = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(noAddress), 1));
        assertTrue(addressError.getMessage().contains("Resolved address is required"));

        ObjectNode noTime = validEntry();
        noTime.putNull("geocodedAt");
        InvalidFilterException timeError = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(noTime), 1));
        assertTrue(timeError.getMessage().contains("Geocode time is required"));
    }

    @Test
    void rejectsOffsetMismatchAndInvalidLocalTime() {
        ObjectNode offsetMismatch = validEntry();
        offsetMismatch.put("timeZoneOffsetMinutes", 0);
        InvalidFilterException offsetError = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(offsetMismatch), 1));
        assertTrue(offsetError.getMessage().contains("UTC offset does not match"));

        ObjectNode badTime = validEntry();
        badTime.put("localTime", "13:99 XM IST");
        InvalidFilterException timeError = assertThrows(
                InvalidFilterException.class, () -> validate(arrayWith(badTime), 1));
        assertTrue(timeError.getMessage().contains("Invalid local capture time"));
    }
}
