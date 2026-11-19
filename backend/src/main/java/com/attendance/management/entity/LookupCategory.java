package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Read-only mapping of dbo.LookupCategory. */
@Entity
@Immutable
@Table(name = "LookupCategory", schema = "dbo")
public class LookupCategory {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LookupCategoryId", length = 1_073_741_823)
    private String code;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LookupCategoryName", length = 1_073_741_823)
    private String name;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "IsActive", length = 1_073_741_823)
    private String active;

    protected LookupCategory() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getActive() {
        return active;
    }
}
