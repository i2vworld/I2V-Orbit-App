package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Read-only mapping of dbo.Feature (features inside each app module). */
@Entity
@Immutable
@Table(name = "Feature", schema = "dbo")
public class Feature {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ModuleId", length = 1_073_741_823)
    private String moduleId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ModuleName", length = 1_073_741_823)
    private String moduleName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "FeatureId", length = 1_073_741_823)
    private String featureId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "FeatureName", length = 1_073_741_823)
    private String featureName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "AliasFeatureId", length = 1_073_741_823)
    private String aliasFeatureId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "IsActive", length = 1_073_741_823)
    private String active;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "TenantId", length = 1_073_741_823)
    private String tenantId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "TenantName", length = 1_073_741_823)
    private String tenantName;

    protected Feature() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getModuleId() {
        return moduleId;
    }

    public String getModuleName() {
        return moduleName;
    }

    public String getFeatureId() {
        return featureId;
    }

    public String getFeatureName() {
        return featureName;
    }

    public String getAliasFeatureId() {
        return aliasFeatureId;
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
