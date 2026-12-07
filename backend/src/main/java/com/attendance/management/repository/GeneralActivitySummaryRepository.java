package com.attendance.management.repository;

import com.attendance.management.entity.GeneralActivity;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;
import java.util.List;

/**
 * Custom fragment that projects the columns needed by the analysis summary in
 * one query instead of loading full entities for large date ranges.
 */
public interface GeneralActivitySummaryRepository {

    /**
     * Rows matching the filter as
     * [activityValue, brand, squadName, dateOfGeneralActivity, expenseText,
     * growersText, jsonData].
     */
    List<Object[]> findSummaryRows(Specification<GeneralActivity> specification);

    /**
     * Rows matching the filter as
     * [latitude, longitude, expenseText, growersText, jsonData, activityValue,
     * brand, crop, unitName, squadName, territoryName, fotName, village].
     */
    List<Object[]> findMapRows(Specification<GeneralActivity> specification);

    /**
     * Unified map rows across the four field-activity sources:
     * [category, latitude, longitude, expenseText, reachText, jsonData,
     * brandText, cropText, unitName, squadName, territoryName, fotName,
     * village, activityValue, detailedType].
     */
    List<Object[]> findUnifiedMapRows(
            String startDate,
            String endDateExclusive,
            String unit,
            String squad,
            String territory,
            String fot,
            Collection<String> allowedUsers);
}
