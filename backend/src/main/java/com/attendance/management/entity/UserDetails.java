package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Read-only mapping of dbo.UserDetails — the real employee directory
 * (username, mobile, role, app version, joining/resign dates, GreytHR id,
 * hierarchy and active flag). Nothing is written back.
 */
@Entity
@Immutable
@Table(name = "UserDetails", schema = "dbo")
public class UserDetails {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "UserName", length = 1_073_741_823)
    private String userName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "FirstName", length = 1_073_741_823)
    private String firstName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LastName", length = 1_073_741_823)
    private String lastName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Mobile", length = 1_073_741_823)
    private String mobile;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "RoleName", length = 1_073_741_823)
    private String roleName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "VersionNo", length = 1_073_741_823)
    private String versionNo;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Password", length = 1_073_741_823)
    private String password;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "DateOfJoining", length = 1_073_741_823)
    private String dateOfJoining;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "DateOfResignOrBreak", length = 1_073_741_823)
    private String dateOfResignOrBreak;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GreytHR", length = 1_073_741_823)
    private String greytHR;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "IsActive", length = 1_073_741_823)
    private String active;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "SupervisorId", length = 1_073_741_823)
    private String supervisorId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ReportManager1", length = 1_073_741_823)
    private String reportManager1;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ReportManager2", length = 1_073_741_823)
    private String reportManager2;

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

    protected UserDetails() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getUserName() {
        return userName;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getMobile() {
        return mobile;
    }

    public String getRoleName() {
        return roleName;
    }

    public String getVersionNo() {
        return versionNo;
    }

    public String getPassword() {
        return password;
    }

    public String getDateOfJoining() {
        return dateOfJoining;
    }

    public String getDateOfResignOrBreak() {
        return dateOfResignOrBreak;
    }

    public String getGreytHR() {
        return greytHR;
    }

    public String getActive() {
        return active;
    }

    public String getSupervisorId() {
        return supervisorId;
    }

    public String getReportManager1() {
        return reportManager1;
    }

    public String getReportManager2() {
        return reportManager2;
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
}
