package com.attendance.management.repository;

import com.attendance.management.entity.AttendanceTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Read-only repository for attendance-correction tickets. No save, delete or
 * update operation is exposed by the service layer.
 */
@Repository
public interface AttendanceTicketRepository
        extends JpaRepository<AttendanceTicket, String>, JpaSpecificationExecutor<AttendanceTicket> {

    @Query("""
            select distinct t.squadName
            from AttendanceTicket t
            where t.squadName is not null
              and trim(t.squadName) <> ''
            order by t.squadName
            """)
    List<String> findDistinctSquadNames();

    @Query("""
            select distinct t.territoryName
            from AttendanceTicket t
            where t.territoryName is not null
              and trim(t.territoryName) <> ''
            order by t.territoryName
            """)
    List<String> findDistinctTerritoryNames();

    @Query("""
            select distinct t.fotName
            from AttendanceTicket t
            where t.fotName is not null
              and trim(t.fotName) <> ''
            order by t.fotName
            """)
    List<String> findDistinctFotNames();
}
