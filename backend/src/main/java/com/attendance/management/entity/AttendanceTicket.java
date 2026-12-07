package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Read-only mapping of the existing dbo.AttendenceTickets table.
 *
 * This table stores attendance-correction requests. It has no primary key in
 * the source database, but _id is unique in the inspected snapshot, so it is
 * used only as the JPA identifier. No insert/update/delete method is exposed.
 */
@Filter(name = "workspaceReadScope", condition = "lower(UserName) in (:allowedUsers)")
@Entity
@Immutable
@Table(name = "AttendenceTickets", schema = "dbo")
public class AttendanceTicket {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ApprovedBy", length = 1_073_741_823)
    private String approvedById;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ApprovedByFirstName", length = 1_073_741_823)
    private String approvedByName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "CreatedDate", length = 1_073_741_823)
    private String createdDate;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Date", length = 1_073_741_823)
    private String correctionDate;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L2Id", length = 1_073_741_823)
    private String unitId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L2Name", length = 1_073_741_823)
    private String unitName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L3Id", length = 1_073_741_823)
    private String squadId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L3Name", length = 1_073_741_823)
    private String squadName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L4Id", length = 1_073_741_823)
    private String territoryId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L4Name", length = 1_073_741_823)
    private String territoryName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L5Id", length = 1_073_741_823)
    private String fotId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L5Name", length = 1_073_741_823)
    private String fotName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Problem", length = 1_073_741_823)
    private String reason;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Status", length = 1_073_741_823)
    private String status;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "UserName", length = 1_073_741_823)
    private String requesterId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "UserFirstName", length = 1_073_741_823)
    private String requesterName;

    protected AttendanceTicket() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getApprovedById() {
        return approvedById;
    }

    public String getApprovedByName() {
        return approvedByName;
    }

    public String getCreatedDate() {
        return createdDate;
    }

    public String getCorrectionDate() {
        return correctionDate;
    }

    public String getUnitId() {
        return unitId;
    }

    public String getUnitName() {
        return unitName;
    }

    public String getSquadId() {
        return squadId;
    }

    public String getSquadName() {
        return squadName;
    }

    public String getTerritoryId() {
        return territoryId;
    }

    public String getTerritoryName() {
        return territoryName;
    }

    public String getFotId() {
        return fotId;
    }

    public String getFotName() {
        return fotName;
    }

    public String getReason() {
        return reason;
    }

    public String getStatus() {
        return status;
    }

    public String getRequesterId() {
        return requesterId;
    }

    public String getRequesterName() {
        return requesterName;
    }
}
