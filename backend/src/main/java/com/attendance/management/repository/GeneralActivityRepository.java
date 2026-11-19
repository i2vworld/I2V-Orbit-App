package com.attendance.management.repository;

import com.attendance.management.entity.GeneralActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface GeneralActivityRepository
        extends JpaRepository<GeneralActivity, String>,
                JpaSpecificationExecutor<GeneralActivity>,
                GeneralActivitySummaryRepository {

    /**
     * Latest activity day as {@code yyyy-MM-dd}. The stored value is ISO text,
     * so MAX over the first ten characters is a date comparison.
     */
    @Query("""
            SELECT MAX(SUBSTRING(a.dateOfGeneralActivity, 1, 10))
            FROM GeneralActivity a
            WHERE a.dateOfGeneralActivity IS NOT NULL
              AND LENGTH(TRIM(a.dateOfGeneralActivity)) >= 10
            """)
    String findLatestActivityDate();

    @Query("""
            SELECT DISTINCT a.activityValue FROM GeneralActivity a
            WHERE a.activityValue IS NOT NULL AND TRIM(a.activityValue) <> ''
            ORDER BY a.activityValue
            """)
    List<String> findDistinctActivityValues();

    @Query("""
            SELECT DISTINCT a.brand FROM GeneralActivity a
            WHERE a.brand IS NOT NULL AND TRIM(a.brand) <> ''
            ORDER BY a.brand
            """)
    List<String> findDistinctBrands();

    @Query("""
            SELECT DISTINCT a.crop FROM GeneralActivity a
            WHERE a.crop IS NOT NULL AND TRIM(a.crop) <> ''
            ORDER BY a.crop
            """)
    List<String> findDistinctCrops();
}
