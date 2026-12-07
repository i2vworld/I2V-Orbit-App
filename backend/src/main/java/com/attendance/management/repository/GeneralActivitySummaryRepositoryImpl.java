package com.attendance.management.repository;

import com.attendance.management.entity.GeneralActivity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

import java.util.Collection;
import java.util.List;

public class GeneralActivitySummaryRepositoryImpl implements GeneralActivitySummaryRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Object[]> findSummaryRows(Specification<GeneralActivity> specification) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<GeneralActivity> root = query.from(GeneralActivity.class);

        query.multiselect(
                root.get("activityValue"),
                root.get("brand"),
                root.get("squadName"),
                root.get("dateOfGeneralActivity"),
                root.get("expenseText"),
                root.get("growersText"),
                root.get("jsonData"));

        if (specification != null) {
            query.where(specification.toPredicate(root, query, cb));
        }

        return entityManager.createQuery(query).getResultList();
    }

    @Override
    public List<Object[]> findMapRows(Specification<GeneralActivity> specification) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<GeneralActivity> root = query.from(GeneralActivity.class);

        query.multiselect(
                root.get("latitude"),
                root.get("longitude"),
                root.get("expenseText"),
                root.get("growersText"),
                root.get("jsonData"),
                root.get("activityValue"),
                root.get("brand"),
                root.get("crop"),
                root.get("unitName"),
                root.get("squadName"),
                root.get("territoryName"),
                root.get("fotName"),
                root.get("village"));

        if (specification != null) {
            query.where(specification.toPredicate(root, query, cb));
        }

        return entityManager.createQuery(query).getResultList();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object[]> findUnifiedMapRows(
            String startDate,
            String endDateExclusive,
            String unit,
            String squad,
            String territory,
            String fot,
            Collection<String> allowedUsers) {

        String base = """
                SELECT * FROM (
                    SELECT 'CP demo' AS category,
                           Lattitude AS latitude,
                           Longitude AS longitude,
                           Expense AS expense,
                           CAST(NULL AS nvarchar(max)) AS reachText,
                           CAST(NULL AS nvarchar(max)) AS jsonData,
                           BrandName AS brandText,
                           CropValue AS cropText,
                           L2Name AS unitName,
                           L3Name AS squadName,
                           L4Name AS territoryName,
                           L5Name AS fotName,
                           Village AS village,
                           CAST(NULL AS nvarchar(max)) AS activityValue,
                           'CP demo' AS detailedType,
                           CreatedBy AS createdBy
                    FROM dbo.Demos
                    WHERE CreatedDate >= :startDate AND CreatedDate < :endDate

                    UNION ALL

                    SELECT 'Seed demo', Lattitude, Longitude, Expense,
                           CAST(NULL AS nvarchar(max)), CAST(NULL AS nvarchar(max)),
                           BrandName, CropValue, L2Name, L3Name, L4Name, L5Name, Village,
                           CAST(NULL AS nvarchar(max)),
                           'Seed demo', CreatedBy
                    FROM dbo.SeedDemos
                    WHERE CreatedDate >= :startDate AND CreatedDate < :endDate

                    UNION ALL

                    SELECT 'Activities', Latitude, Longitude, Expense,
                           GeneralActivityFarmersCount, JsonData,
                           CAST(NULL AS nvarchar(max)), CAST(NULL AS nvarchar(max)),
                           L2Name, L3Name, L4Name, L5Name, GeneralActivityVillage, ActivityValue,
                           GeneralActivityValue, CreatedBy
                    FROM dbo.GeneralActivities
                    WHERE DateOfGeneralActivity >= :startDate AND DateOfGeneralActivity < :endDate

                    UNION ALL

                    SELECT 'Growers',
                           COALESCE(NULLIF(Latitude, ''), Lattitude) AS latitude,
                           Longitude,
                           CAST(NULL AS nvarchar(max)) AS expense,
                           CAST(NULL AS nvarchar(max)) AS reachText,
                           CAST(NULL AS nvarchar(max)) AS jsonData,
                           CAST(NULL AS nvarchar(max)) AS brandText,
                           CAST(NULL AS nvarchar(max)) AS cropText,
                           L2Name, L3Name, L4Name, L5Name, L5Name AS village,
                           CAST(NULL AS nvarchar(max)) AS activityValue,
                           'Grower registration' AS detailedType,
                           CreatedBy
                    FROM dbo.FarmerRegistration
                    WHERE CreatedDate >= :startDate AND CreatedDate < :endDate
                ) map_rows
                WHERE 1 = 1
                """;

        StringBuilder sql = new StringBuilder(base);
        if (allowedUsers != null && !allowedUsers.isEmpty()) {
            sql.append(" AND lower(createdBy) in (:allowedUsers)");
        }
        if (unit != null && !unit.isBlank()) {
            sql.append(" AND unitName = :unit");
        }
        if (squad != null && !squad.isBlank()) {
            sql.append(" AND squadName = :squad");
        }
        if (territory != null && !territory.isBlank()) {
            sql.append(" AND territoryName = :territory");
        }
        if (fot != null && !fot.isBlank()) {
            sql.append(" AND fotName = :fot");
        }

        jakarta.persistence.Query query = entityManager.createNativeQuery(sql.toString());
        query.setParameter("startDate", startDate);
        query.setParameter("endDate", endDateExclusive);
        if (allowedUsers != null && !allowedUsers.isEmpty()) {
            query.setParameter("allowedUsers", allowedUsers);
        }
        if (unit != null && !unit.isBlank()) {
            query.setParameter("unit", unit);
        }
        if (squad != null && !squad.isBlank()) {
            query.setParameter("squad", squad);
        }
        if (territory != null && !territory.isBlank()) {
            query.setParameter("territory", territory);
        }
        if (fot != null && !fot.isBlank()) {
            query.setParameter("fot", fot);
        }

        return query.getResultList();
    }
}
