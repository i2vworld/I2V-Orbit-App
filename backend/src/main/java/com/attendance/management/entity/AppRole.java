package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Read-only mapping of dbo.Role (the source role registry). */
@Entity
@Immutable
@Table(name = "Role", schema = "dbo")
public class AppRole {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "RoleId", length = 1_073_741_823)
    private String roleId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "RoleName", length = 1_073_741_823)
    private String roleName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "HighestSalesAreaLevelAccessField", length = 1_073_741_823)
    private String geoLevel;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "IsActive", length = 1_073_741_823)
    private String active;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "TenantId", length = 1_073_741_823)
    private String tenantId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "TenantName", length = 1_073_741_823)
    private String tenantName;

    protected AppRole() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getRoleId() {
        return roleId;
    }

    public String getRoleName() {
        return roleName;
    }

    public String getGeoLevel() {
        return geoLevel;
    }

    public String getActive() {
        return active;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getTenantName() {
        return tenantName;
    }
}
