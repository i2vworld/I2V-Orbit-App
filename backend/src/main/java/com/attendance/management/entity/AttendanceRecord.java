package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.ParamDef;
import org.hibernate.type.SqlTypes;

/**
 * Read-only mapping of the existing dbo.Attendence table.
 *
 * The SQL Server table is a flattened export:
 *  - it has no database primary key or indexes,
 *  - every column is nullable nvarchar(max),
 *  - attendance dates and punch times are stored as ISO-8601 text.
 *
 * _id is unique in the inspected data, so it is used as the JPA identifier.
 * No insert/update/delete code exists for this entity.
 */
@FilterDef(
        name = "workspaceReadScope",
        parameters = @ParamDef(name = "allowedUsers", type = String.class))
@Filter(name = "workspaceReadScope", condition = "lower(UserName) in (:allowedUsers)")
@Entity
@Immutable
@Table(name = "Attendence", schema = "dbo")
public class AttendanceRecord {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Date", length = 1_073_741_823)
    private String attendanceDate;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "AttendenceStatus", length = 1_073_741_823)
    private String attendanceStatus;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "PunchInTime", length = 1_073_741_823)
    private String punchInTime;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "PunchOutTime", length = 1_073_741_823)
    private String punchOutTime;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Duration", length = 1_073_741_823)
    private String duration;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "UserName", length = 1_073_741_823)
    private String userName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "UserFirstName", length = 1_073_741_823)
    private String userFirstName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "AttendenceLocalId", length = 1_073_741_823)
    private String attendanceLocalId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L1Id", length = 1_073_741_823)
    private String l1Id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L1Name", length = 1_073_741_823)
    private String l1Name;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L2Id", length = 1_073_741_823)
    private String l2Id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L2Name", length = 1_073_741_823)
    private String l2Name;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L3Id", length = 1_073_741_823)
    private String l3Id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L3Name", length = 1_073_741_823)
    private String l3Name;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L4Id", length = 1_073_741_823)
    private String l4Id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L4Name", length = 1_073_741_823)
    private String l4Name;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L5Id", length = 1_073_741_823)
    private String l5Id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L5Name", length = 1_073_741_823)
    private String l5Name;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "NightHalt", length = 1_073_741_823)
    private String nightHalt;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "PunchInLatitude", length = 1_073_741_823)
    private String punchInLatitude;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "PunchInLongitude", length = 1_073_741_823)
    private String punchInLongitude;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "PunchOutLatitude", length = 1_073_741_823)
    private String punchOutLatitude;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "PunchOutLongitude", length = 1_073_741_823)
    private String punchOutLongitude;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Kilometers", length = 1_073_741_823)
    private String kilometers;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ApprovedKilometers", length = 1_073_741_823)
    private String approvedKilometers;

    protected AttendanceRecord() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getAttendanceDate() {
        return attendanceDate;
    }

    public String getAttendanceStatus() {
        return attendanceStatus;
    }

    public String getPunchInTime() {
        return punchInTime;
    }

    public String getPunchOutTime() {
        return punchOutTime;
    }

    public String getDuration() {
        return duration;
    }

    public String getUserName() {
        return userName;
    }

    public String getUserFirstName() {
        return userFirstName;
    }

    public String getAttendanceLocalId() {
        return attendanceLocalId;
    }

    public String getL1Id() {
        return l1Id;
    }

    public String getL1Name() {
        return l1Name;
    }

    public String getL2Id() {
        return l2Id;
    }

    public String getL2Name() {
        return l2Name;
    }

    public String getL3Id() {
        return l3Id;
    }

    public String getL3Name() {
        return l3Name;
    }

    public String getL4Id() {
        return l4Id;
    }

    public String getL4Name() {
        return l4Name;
    }

    public String getL5Id() {
        return l5Id;
    }

    public String getL5Name() {
        return l5Name;
    }

    public String getNightHalt() {
        return nightHalt;
    }

    public String getPunchInLatitude() {
        return punchInLatitude;
    }

    public String getPunchInLongitude() {
        return punchInLongitude;
    }

    public String getPunchOutLatitude() {
        return punchOutLatitude;
    }

    public String getPunchOutLongitude() {
        return punchOutLongitude;
    }

    public String getKilometers() {
        return kilometers;
    }

    public String getApprovedKilometers() {
        return approvedKilometers;
    }
}
