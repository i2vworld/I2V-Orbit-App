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
 * Read-only mapping of the existing dbo.Leaves table.
 *
 * Leave dates are stored as dd-MM-yyyy text and the workflow status is stored
 * as a text code. The table has no declared primary key, but _id is unique in
 * the inspected snapshot and is used only as the JPA identifier. No
 * insert/update/delete operation is exposed.
 */
@Filter(name = "workspaceReadScope", condition = "lower(UserName) in (:allowedUsers)")
@Entity
@Immutable
@Table(name = "Leaves", schema = "dbo")
public class LeaveRecord {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "UserName", length = 1_073_741_823)
    private String userId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "UserFirstName", length = 1_073_741_823)
    private String employeeName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "RoleName", length = 1_073_741_823)
    private String roleName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L2Name", length = 1_073_741_823)
    private String unitName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L3Name", length = 1_073_741_823)
    private String squadName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L4Name", length = 1_073_741_823)
    private String territoryName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L5Name", length = 1_073_741_823)
    private String fotName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "FromDate", length = 1_073_741_823)
    private String fromDate;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ToDate", length = 1_073_741_823)
    private String toDate;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LeavePurpose", length = 1_073_741_823)
    private String purpose;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ApprovedBy", length = 1_073_741_823)
    private String approvedById;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ApprovedFirstName", length = 1_073_741_823)
    private String approvedByName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LeaveStatus", length = 1_073_741_823)
    private String statusCode;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "CreatedDate", length = 1_073_741_823)
    private String createdDate;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ApprovedDate", length = 1_073_741_823)
    private String approvedDate;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Remarks", length = 1_073_741_823)
    private String remarks;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ApprovalRemarks", length = 1_073_741_823)
    private String approvalRemarks;

    protected LeaveRecord() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public String getRoleName() {
        return roleName;
    }

    public String getUnitName() {
        return unitName;
    }

    public String getSquadName() {
        return squadName;
    }

    public String getTerritoryName() {
        return territoryName;
    }

    public String getFotName() {
        return fotName;
    }

    public String getFromDate() {
        return fromDate;
    }

    public String getToDate() {
        return toDate;
    }

    public String getPurpose() {
        return purpose;
    }

    public String getApprovedById() {
        return approvedById;
    }

    public String getApprovedByName() {
        return approvedByName;
    }

    public String getStatusCode() {
        return statusCode;
    }

    public String getCreatedDate() {
        return createdDate;
    }

    public String getApprovedDate() {
        return approvedDate;
    }

    public String getRemarks() {
        return remarks;
    }

    public String getApprovalRemarks() {
        return approvalRemarks;
    }
}
