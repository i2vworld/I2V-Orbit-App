package com.attendance.management.security;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Filter;
import org.hibernate.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

/**
 * Activates the Hibernate read scope for the current request.
 *
 * <p>Admin scopes disable the filter. All other scopes restrict the mapped
 * attendance, activity, leave and correction entities to the resolved employee
 * set. Native demo/map queries are scoped separately in their repositories.</p>
 */
@Component
public class WorkspaceScopeFilter {

    public static final String FILTER_NAME = "workspaceReadScope";
    private static final Logger log = LoggerFactory.getLogger(WorkspaceScopeFilter.class);
    private static volatile WorkspaceScopeFilter instance;

    @PersistenceContext
    private EntityManager entityManager;

    public WorkspaceScopeFilter() {
        instance = this;
    }

    /**
     * Activates the scope on the current transactional EntityManager. Service
     * methods call this after their transaction has started, which guarantees
     * the filter and the repository query use the same Hibernate session.
     */
    public static void activateCurrent() {
        WorkspaceScopeFilter current = instance;
        if (current == null) {
            return;
        }
        current.activate(WorkspaceAccessContext.current());
    }

    /**
     * Activate the read scope for attendance, leave, correction and night-halt
     * reporting. Roles with FIELDFORCE enabled can read all employees for
     * these reports, while other modules keep their normal workspace scope.
     */
    public static void activateAttendanceCurrent() {
        WorkspaceScopeFilter current = instance;
        if (current == null) {
            return;
        }
        current.activateForAttendance(WorkspaceAccessContext.current());
    }

    public void activateForAttendance(WorkspaceAccess access) {
        if (access == null) {
            return;
        }
        if (access.canViewAllAttendance()) {
            Session session = entityManager.unwrap(Session.class);
            session.disableFilter(FILTER_NAME);
            return;
        }
        activate(access);
    }

    public void activate(WorkspaceAccess access) {
        Session session = entityManager.unwrap(Session.class);
        if (access.allEmployees()) {
            session.disableFilter(FILTER_NAME);
            return;
        }
        Filter filter = session.enableFilter(FILTER_NAME);
        filter.setParameterList("allowedUsers", new ArrayList<>(access.visibleUserNames()));
  }

    public void deactivate() {
        try {
            entityManager.unwrap(Session.class).disableFilter(FILTER_NAME);
        } catch (RuntimeException ex) {
            log.debug("Could not clear workspace scope filter", ex);
        }
    }

    /**
     * Disables the active scope for the current request. Used by workflows such
     * as Operations Manager leave approval that need cross-team visibility.
     */
    public static void deactivateCurrent() {
        WorkspaceScopeFilter current = instance;
        if (current != null) {
            current.deactivate();
        }
    }
}
