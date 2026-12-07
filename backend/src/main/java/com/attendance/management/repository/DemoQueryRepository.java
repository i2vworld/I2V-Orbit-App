package com.attendance.management.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * Read-only queries over dbo.Demos and dbo.SeedDemos. The flat brand columns
 * are blank in this export, so JsonData is returned for the service to parse.
 */
@Repository
public class DemoQueryRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<Object[]> loadRows(String startDate,
                                   String endDateExclusive,
                                   Collection<String> allowedUsers) {
        String scope = allowedUsers == null || allowedUsers.isEmpty()
                ? ""
                : " AND lower(CreatedBy) in (:allowedUsers)";
        String sql = """
                SELECT 'CP' AS source, d._id, d.FarmerName, d.FarmerMobile, d.FarmerLocalId,
                       d.CropValue, d.TotalAcres, d.EfficacyValue, d.DemoStatus, d.CreatedDate,
                       d.L2Name, d.L3Name, d.L4Name, d.L5Name, d.Village, d.DemoQuantity, d.JsonData
                FROM dbo.Demos d
                WHERE d.CreatedDate >= :startDate AND d.CreatedDate < :endDate
                """ + scope + """
                UNION ALL
                SELECT 'Seed', s._id, s.FarmerName, s.FarmerMobile, s.FarmerLocalId,
                       s.CropValue, s.TotalAcres, CAST(NULL AS nvarchar(max)), s.SeedDemoStatus,
                       s.CreatedDate, s.L2Name, s.L3Name, s.L4Name, s.L5Name, s.Village, s.DemoQuantity, s.JsonData
                FROM dbo.SeedDemos s
                WHERE s.CreatedDate >= :startDate AND s.CreatedDate < :endDate
                """ + scope;

        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("startDate", startDate);
        query.setParameter("endDate", endDateExclusive);
        if (!scope.isEmpty()) {
            query.setParameter("allowedUsers", allowedUsers);
        }
        return query.getResultList();
    }

    @Transactional(readOnly = true)
    public String findLatestDate() {
        String sql = """
                SELECT MAX(created) FROM (
                    SELECT MAX(CreatedDate) AS created FROM dbo.Demos
                    UNION ALL
                    SELECT MAX(CreatedDate) AS created FROM dbo.SeedDemos
                ) latest
                """;
        Object value = entityManager.createNativeQuery(sql).getSingleResult();
        return value == null ? null : value.toString();
    }
}
