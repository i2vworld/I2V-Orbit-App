package com.attendance.management.dto;

/**
 * Optional device coordinates for a mobile attendance action.
 *
 * <p>The employee identity is never accepted from the client; it comes from the
 * verified JWT security context. Location is currently optional because the
 * existing legacy export and backend contain no enforceable geofence rule.</p>
 */
public record MobileAttendancePunchRequest(
        String latitude,
        String longitude
) {
    public MobileAttendancePunchRequest {
        latitude = normalise(latitude);
        longitude = normalise(longitude);
    }

    public static MobileAttendancePunchRequest empty() {
        return new MobileAttendancePunchRequest(null, null);
    }

    private static String normalise(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
