package com.attendance.management.service;

import java.util.Locale;

/** Shared display/order helpers for the legacy GO_ activity lookup categories. */
final class ActivityCatalogNames {

    private ActivityCatalogNames() {
    }

    static String displayCategoryName(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return "";
        }
        if (value.regionMatches(true, 0, "GO_", 0, 3)) {
            value = value.substring(3);
        }
        value = value.replace('_', ' ').trim();
        StringBuilder out = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (i > 0
                    && Character.isUpperCase(current)
                    && (Character.isLowerCase(value.charAt(i - 1))
                        || Character.isDigit(value.charAt(i - 1)))) {
                out.append(' ');
            }
            out.append(current);
        }
        return out.toString().replaceAll("\\s+", " ").trim();
    }

    static int displayOrder(String id) {
        if (id == null) {
            return Integer.MAX_VALUE;
        }
        String digits = id.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return Integer.MAX_VALUE;
        }
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException ex) {
            return Integer.MAX_VALUE;
        }
    }

    static boolean isActivityCategory(String rawName) {
        String value = rawName == null ? "" : rawName.trim().toUpperCase(Locale.ROOT);
        return value.startsWith("GO_");
    }
}