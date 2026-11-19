package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Read-only mapping of dbo.Module (the app module registry). */
@Entity
@Immutable
@Table(name = "Module", schema = "dbo")
public class AppModule {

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
    @Column(name = "IsActive", length = 1_073_741_823)
    private String active;

    protected AppModule() {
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

    public String getActive() {
        return active;
    }
}
