package com.attendance.management.repository;

import com.attendance.management.entity.GeneralActivity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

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
}
