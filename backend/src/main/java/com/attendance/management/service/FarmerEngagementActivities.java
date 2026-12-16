package com.attendance.management.service;

import java.util.Locale;
import java.util.Set;

/**
 * Stable activity identities that share the Farmer Engagement activity form.
 *
 * <p>Product demonstration ({@code LKP0528}) and Others ({@code LKP0529})
 * intentionally remain on their existing separate form and are not members of
 * this set.</p>
 */
public final class FarmerEngagementActivities {

    public static final String CATEGORY_ID = "LC0043";
    public static final String DEFAULT_ACTIVITY_ID = "LKP0518";

    private static final Set<String> FORM_ACTIVITY_IDS = Set.of(
            "LKP0518", // Farmer meeting
            "LKP0519", // Charcha vedika / Panal
            "LKP0520", // Village games(Snake and Ladder etc)
            "LKP0521", // Rangoli / Kite / Slow cycling
            "LKP0522", // Stick walkers / Puppet / Doll, Drummer
            "LKP0523", // Special rally
            "LKP0524", // KIOSKs / General campaign
            "LKP0525", // Crop clinic
            "LKP0526", // Product launch
            "LKP0527"  // Farmer field visit
    );

    private FarmerEngagementActivities() {
    }

    public static boolean isSupported(String activityId) {
        return FORM_ACTIVITY_IDS.contains(normalize(activityId));
    }

    public static String normalize(String activityId) {
        return activityId == null ? "" : activityId.trim().toUpperCase(Locale.ROOT);
    }

    public static String resolve(String activityId) {
        String normalized = normalize(activityId);
        return normalized.isEmpty() ? DEFAULT_ACTIVITY_ID : normalized;
    }
}
