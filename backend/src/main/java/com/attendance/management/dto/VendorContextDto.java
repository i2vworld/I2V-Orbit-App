package com.attendance.management.dto;

import java.util.List;

/**
 * Location scope for the signed-in Operations Manager when creating a vendor.
 * Primary names are populated when the mapping resolves to a single value.
 */
public record VendorContextDto(
        boolean operationsManager,
        String unitName,
        String squadName,
        String territoryName,
        List<String> units,
        List<String> squads,
        List<String> territories
) {
}
