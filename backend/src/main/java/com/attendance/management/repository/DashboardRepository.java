package com.attendance.management.repository;

import com.attendance.management.dto.AttendanceTrendPointDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Read-only aggregate queries used by the Home dashboard. These queries never
 * write to the legacy tables and apply the same workspace employee scope as
 * the existing Activities/Attendance workspaces.
 */
@Repository
public class DashboardRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public List<AttendanceTrendPointDto> findAttendanceTrend(
            String startDate,
            String endDate,
            Collection<String> presentStatuses,
            String absentStatus,
            Collection<String> allowedUsers) {

        // The legacy Attendence table can hold more than one row for the same
        // employee on the same date (for example a StartedWork punch row plus
        // a final FullDay row, or repeated sync rows). Collapse each employee
        // to one result per day before computing dashboard totals so Total,
        // Present and Absent reconcile. When rows conflict, keep the strongest
        // status in order: full/present, half day, started work, absent,
        // not marked, then any unknown status.
        StringBuilder sql = new StringBuilder("""
                WITH normalized AS (
                    SELECT CAST(SUBSTRING([Date], 1, 10) AS nvarchar(10)) AS day,
                           LOWER(LTRIM(RTRIM(COALESCE([UserName], '')))) AS userNameKey,
                           LOWER(LTRIM(RTRIM(COALESCE([AttendenceStatus], '')))) AS statusKey
                    FROM dbo.Attendence
                    WHERE CAST(SUBSTRING([Date], 1, 10) AS nvarchar(10)) BETWEEN :startDate AND :endDate
                """);

        if (allowedUsers != null) {
            if (allowedUsers.isEmpty()) {
                return List.of();
            }
            sql.append(" AND LOWER([UserName]) IN (:allowedUsers)");
        }
        sql.append("""
                ),
                ranked AS (
                    SELECT day,
                           userNameKey,
                           statusKey,
                           ROW_NUMBER() OVER (
                               PARTITION BY day, userNameKey
                               ORDER BY CASE
                                   WHEN statusKey IN ('fullday', 'present') THEN 1
                                   WHEN statusKey = 'halfday' THEN 2
                                   WHEN statusKey = 'startedwork' THEN 3
                                   WHEN statusKey = 'absent' THEN 4
                                   WHEN statusKey = '' THEN 5
                                   ELSE 6
                               END,
                               statusKey
                           ) AS rn
                    FROM normalized
                    WHERE userNameKey <> ''
                )
                SELECT day,
                       COUNT_BIG(*) AS employeeCount,
                       COUNT_BIG(*) AS recordCount,
                       SUM(CASE WHEN statusKey IN (:presentStatuses) THEN 1 ELSE 0 END) AS presentCount,
                       SUM(CASE WHEN statusKey = :absentStatus THEN 1 ELSE 0 END) AS absentCount,
                       SUM(CASE WHEN statusKey = '' THEN 1 ELSE 0 END) AS notMarkedCount
                FROM ranked
                WHERE rn = 1
                GROUP BY day
                ORDER BY day
                """);

        Query query = entityManager.createNativeQuery(sql.toString());
        query.setParameter("presentStatuses", new ArrayList<>(presentStatuses));
        query.setParameter("absentStatus", absentStatus);
        query.setParameter("startDate", startDate);
        query.setParameter("endDate", endDate);
        if (allowedUsers != null) {
            query.setParameter("allowedUsers", new ArrayList<>(allowedUsers));
        }

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<AttendanceTrendPointDto> points = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            if (row == null || row[0] == null) {
                continue;
            }
            String day = String.valueOf(row[0]).trim();
            if (day.length() > 10) {
                day = day.substring(0, 10);
            }
            long employeeCount = asLong(row[1]);
            long recordCount = asLong(row[2]);
            long presentCount = asLong(row[3]);
            long absentCount = asLong(row[4]);
            long notMarkedCount = asLong(row[5]);
            int presentPercent = recordCount == 0
                    ? 0
                    : (int) Math.round(presentCount * 100.0 / recordCount);
            points.add(new AttendanceTrendPointDto(
                    day,
                    employeeCount,
                    recordCount,
                    presentCount,
                    absentCount,
                    notMarkedCount,
                    presentPercent));
        }
        return points;
    }

    public long[] findFieldOpsCounts(
            String startDate,
            String endDate,
            Collection<String> allowedUsers) {

        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(DISTINCT COALESCE(
                           NULLIF(LTRIM(RTRIM([L4Name])), ''),
                           NULLIF(LTRIM(RTRIM([L3Name])), ''),
                           NULLIF(LTRIM(RTRIM([L2Name])), '')
                       )) AS activeRegions,
                       COUNT(DISTINCT CASE
                           WHEN [CreatedBy] IS NULL OR LTRIM(RTRIM([CreatedBy])) = '' THEN NULL
                           ELSE LOWER(LTRIM(RTRIM([CreatedBy])))
                       END) AS fieldStaff
                FROM dbo.GeneralActivities
                WHERE CAST(SUBSTRING([DateOfGeneralActivity], 1, 10) AS nvarchar(10))
                      BETWEEN :startDate AND :endDate
                """);

        if (allowedUsers != null) {
            if (allowedUsers.isEmpty()) {
                return new long[] {0L, 0L};
            }
            sql.append(" AND LOWER([CreatedBy]) IN (:allowedUsers)");
        }

        Query query = entityManager.createNativeQuery(sql.toString());
        query.setParameter("startDate", startDate);
        query.setParameter("endDate", endDate);
        if (allowedUsers != null) {
            query.setParameter("allowedUsers", new ArrayList<>(allowedUsers));
        }

        Object result = query.getSingleResult();
        if (result instanceof Object[] row) {
            return new long[] {asLong(row[0]), asLong(row[1])};
        }
        return new long[] {0L, 0L};
    }

    private static long asLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
