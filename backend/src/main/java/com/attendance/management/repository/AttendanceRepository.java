package com.attendance.management.repository;

import com.attendance.management.entity.AttendanceRecord;
import com.attendance.management.repository.projection.AttendanceSheetRowProjection;
import com.attendance.management.repository.projection.HierarchyNameProjection;
import com.attendance.management.repository.projection.HierarchyStatsProjection;
import com.attendance.management.repository.projection.KilometresProjection;
import com.attendance.management.repository.projection.EmployeeStatsProjection;
import com.attendance.management.repository.projection.UserDirectoryProjection;
import com.attendance.management.repository.projection.MetaProjection;
import com.attendance.management.repository.projection.NightHaltRecordProjection;
import com.attendance.management.repository.projection.StatusCountProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * All queries are parameterized. No user input is concatenated into SQL or
 * JPQL. The app never writes to the legacy attendance table.
 */
@Repository
public interface AttendanceRepository
        extends JpaRepository<AttendanceRecord, String>, JpaSpecificationExecutor<AttendanceRecord> {

    @Query("""
            select min(e.attendanceDate) as minDate,
                   max(e.attendanceDate) as maxDate,
                   count(e) as recordCount,
                   count(distinct e.userName) as employeeCount
            from AttendanceRecord e
            where e.attendanceDate is not null
              and trim(e.attendanceDate) <> ''
            """)
    MetaProjection findMeta();

    @Query("""
            select max(e.attendanceDate)
            from AttendanceRecord e
            where e.attendanceDate is not null
              and trim(e.attendanceDate) <> ''
            """)
    String findLatestDate();

    @Query("""
            select e.attendanceStatus as status, count(e) as recordCount
            from AttendanceRecord e
            group by e.attendanceStatus
            order by count(e) desc
            """)
    List<StatusCountProjection> countAllStatuses();

    @Query("""
            select e.l2Id as id, e.l2Name as name, count(e) as useCount
            from AttendanceRecord e
            where e.l2Id is not null
              and trim(e.l2Id) <> ''
              and e.l2Name is not null
              and trim(e.l2Name) <> ''
            group by e.l2Id, e.l2Name
            """)
    List<HierarchyNameProjection> findUnitNames();

    @Query("""
            select e.l3Id as id, e.l3Name as name, count(e) as useCount
            from AttendanceRecord e
            where e.l2Id = :unitId
              and e.l3Id is not null
              and trim(e.l3Id) <> ''
              and e.l3Name is not null
              and trim(e.l3Name) <> ''
            group by e.l3Id, e.l3Name
            """)
    List<HierarchyNameProjection> findSquadNames(@Param("unitId") String unitId);

    @Query("""
            select e.l4Id as id, e.l4Name as name, count(e) as useCount
            from AttendanceRecord e
            where e.l3Id = :squadId
              and e.l4Id is not null
              and trim(e.l4Id) <> ''
              and e.l4Name is not null
              and trim(e.l4Name) <> ''
            group by e.l4Id, e.l4Name
            """)
    List<HierarchyNameProjection> findTerritoryNames(@Param("squadId") String squadId);

    @Query("""
            select e.l2Id as id,
                   count(distinct e.userName) as employeeCount,
                   sum(case when lower(trim(e.attendanceStatus)) in :presentStatuses then 1 else 0 end) as presentCount,
                   sum(case when lower(trim(e.attendanceStatus)) = :absentStatus then 1 else 0 end) as absentCount,
                   count(e) as recordCount,
                   count(distinct case when e.l4Id is not null and trim(e.l4Id) <> '' then e.l4Id else null end) as locationCount
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and e.l2Id is not null
              and trim(e.l2Id) <> ''
            group by e.l2Id
            """)
    List<HierarchyStatsProjection> findUnitStats(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("presentStatuses") Collection<String> presentStatuses,
            @Param("absentStatus") String absentStatus);

    @Query("""
            select e.l3Id as id,
                   count(distinct e.userName) as employeeCount,
                   sum(case when lower(trim(e.attendanceStatus)) in :presentStatuses then 1 else 0 end) as presentCount,
                   sum(case when lower(trim(e.attendanceStatus)) = :absentStatus then 1 else 0 end) as absentCount,
                   count(e) as recordCount,
                   count(distinct case when e.l4Id is not null and trim(e.l4Id) <> '' then e.l4Id else null end) as locationCount
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and e.l2Id = :unitId
              and e.l3Id is not null
              and trim(e.l3Id) <> ''
            group by e.l3Id
            """)
    List<HierarchyStatsProjection> findSquadStats(
            @Param("unitId") String unitId,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("presentStatuses") Collection<String> presentStatuses,
            @Param("absentStatus") String absentStatus);

    @Query("""
            select e.l4Id as id,
                   count(distinct e.userName) as employeeCount,
                   sum(case when lower(trim(e.attendanceStatus)) in :presentStatuses then 1 else 0 end) as presentCount,
                   sum(case when lower(trim(e.attendanceStatus)) = :absentStatus then 1 else 0 end) as absentCount,
                   count(e) as recordCount,
                   count(distinct case when e.l5Id is not null and trim(e.l5Id) <> '' then e.l5Id else null end) as locationCount
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and e.l3Id = :squadId
              and e.l4Id is not null
              and trim(e.l4Id) <> ''
            group by e.l4Id
            """)
    List<HierarchyStatsProjection> findTerritoryStats(
            @Param("squadId") String squadId,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("presentStatuses") Collection<String> presentStatuses,
            @Param("absentStatus") String absentStatus);

    @Query("""
            select e.attendanceStatus as status, count(e) as recordCount
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and (coalesce(:unitId, '') = '' or e.l2Id = :unitId)
              and (coalesce(:squadId, '') = '' or e.l3Id = :squadId)
              and (coalesce(:territoryId, '') = '' or e.l4Id = :territoryId)
              and (:statusMode = 0
                   or (:statusMode = 1 and lower(trim(e.attendanceStatus)) = coalesce(:statusValue, ''))
                   or (:statusMode = 2 and (e.attendanceStatus is null or trim(e.attendanceStatus) = '')))
              and (coalesce(:searchTerm, '') = ''
                   or locate(:searchTerm, lower(coalesce(e.userName, ''))) > 0
                   or locate(:searchTerm, lower(coalesce(e.userFirstName, ''))) > 0
                   or locate(:searchTerm, lower(coalesce(e.attendanceLocalId, ''))) > 0)
            group by e.attendanceStatus
            order by count(e) desc
            """)
    List<StatusCountProjection> summarise(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("unitId") String unitId,
            @Param("squadId") String squadId,
            @Param("territoryId") String territoryId,
            @Param("statusMode") int statusMode,
            @Param("statusValue") String statusValue,
            @Param("searchTerm") String searchTerm);

    @Query("""
            select count(distinct e.userName)
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and (coalesce(:unitId, '') = '' or e.l2Id = :unitId)
              and (coalesce(:squadId, '') = '' or e.l3Id = :squadId)
              and (coalesce(:territoryId, '') = '' or e.l4Id = :territoryId)
              and (:statusMode = 0
                   or (:statusMode = 1 and lower(trim(e.attendanceStatus)) = coalesce(:statusValue, ''))
                   or (:statusMode = 2 and (e.attendanceStatus is null or trim(e.attendanceStatus) = '')))
              and (coalesce(:searchTerm, '') = ''
                   or locate(:searchTerm, lower(coalesce(e.userName, ''))) > 0
                   or locate(:searchTerm, lower(coalesce(e.userFirstName, ''))) > 0
                   or locate(:searchTerm, lower(coalesce(e.attendanceLocalId, ''))) > 0)
            """)
    long countDistinctEmployees(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("unitId") String unitId,
            @Param("squadId") String squadId,
            @Param("territoryId") String territoryId,
            @Param("statusMode") int statusMode,
            @Param("statusValue") String statusValue,
            @Param("searchTerm") String searchTerm);

    @Query("""
            select e.userName as userId,
                   e.userFirstName as employeeName,
                   e.l2Name as unitName,
                   e.l3Name as squadName,
                   e.l4Name as territoryName,
                   e.l5Name as fotName,
                   e.l1Name as countryName,
                   e.attendanceDate as attendanceDate,
                   e.nightHalt as nightHalt
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and e.userName is not null
              and trim(e.userName) <> ''
            order by e.userName asc, e.attendanceDate asc
            """)
    List<NightHaltRecordProjection> findNightHaltRows(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate);

    /**
     * One row per employee for the HR/Admin stats views. present/full/night
     * halt counts are DISTINCT attendance dates, so duplicate legacy rows do
     * not inflate them.
     */
    @Query("""
            select e.userName as userId,
                   max(e.userFirstName) as employeeName,
                   max(e.l2Name) as unitName,
                   max(e.l3Name) as squadName,
                   max(e.l4Name) as territoryName,
                   max(e.l5Name) as fotName,
                   max(e.l1Name) as countryName,
                   count(distinct case when lower(trim(e.attendanceStatus)) in :presentStatuses
                                       then e.attendanceDate end) as presentDays,
                   count(distinct case when lower(trim(e.attendanceStatus)) = 'fullday'
                                       then e.attendanceDate end) as fullDays,
                   count(distinct case when e.nightHalt is not null
                                        and trim(e.nightHalt) <> ''
                                        and trim(e.nightHalt) <> '0'
                                       then e.attendanceDate end) as nightHalts
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and e.userName is not null
              and trim(e.userName) <> ''
            group by e.userName
            """)
    List<EmployeeStatsProjection> findEmployeeStats(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("presentStatuses") Collection<String> presentStatuses);

    /**
     * Raw attendance rows for the HR monthly attendance sheet. The workspace
     * read scope filter applies because the query selects the mapped entity.
     */
    @Query("""
            select e.userName as userId,
                   e.userFirstName as employeeName,
                   e.attendanceDate as attendanceDate,
                   e.attendanceStatus as attendanceStatus,
                   e.nightHalt as nightHalt,
                   e.approvedKilometers as approvedKilometers,
                   e.l2Name as unitName,
                   e.l3Name as squadName,
                   e.l4Name as territoryName,
                   e.l5Name as fotName
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and e.userName is not null
              and trim(e.userName) <> ''
            order by e.userName asc, e.attendanceDate asc
            """)
    List<AttendanceSheetRowProjection> findAttendanceSheetRows(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate);

    /**
     * Stored kilometre text per row for the period. The service parses and
     * sums these in Java because the legacy column is nvarchar.
     */
    @Query("""
            select e.userName as userId,
                   e.approvedKilometers as kilometres
            from AttendanceRecord e
            where e.attendanceDate between :startDate and :endDate
              and e.userName is not null
              and trim(e.userName) <> ''
              and e.approvedKilometers is not null
              and trim(e.approvedKilometers) <> ''
            """)
    List<KilometresProjection> findTravelledKilometres(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate);

    /**
     * One row per employee for the admin user directory: name, hierarchy,
     * first/last attendance date and row count (all time, cached by the
     * service because the heap has no indexes).
     */
    @Query("""
            select e.userName as userId,
                   max(e.userFirstName) as employeeName,
                   max(e.l1Name) as countryName,
                   max(e.l2Name) as unitName,
                   max(e.l3Name) as squadName,
                   min(e.attendanceDate) as firstDate,
                   max(e.attendanceDate) as lastDate,
                   count(e) as recordCount
            from AttendanceRecord e
            where e.userName is not null
              and trim(e.userName) <> ''
            group by e.userName
            """)
    List<UserDirectoryProjection> findUserDirectory();
}
