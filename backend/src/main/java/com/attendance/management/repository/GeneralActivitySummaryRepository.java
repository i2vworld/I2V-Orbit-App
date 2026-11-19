package com.attendance.management.repository;

import com.attendance.management.entity.GeneralActivity;
import org.springframework.data.jpa.domain.Specification;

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
}
