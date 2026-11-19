package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Read-only mapping of dbo.Brand (name/category/segment are multilingual JSON text). */
@Entity
@Immutable
@Table(name = "Brand", schema = "dbo")
public class Brand {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "BrandName", length = 1_073_741_823)
    private String brandName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ProductCategoryName", length = 1_073_741_823)
    private String categoryName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ProductSegment", length = 1_073_741_823)
    private String segmentName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "IsActive", length = 1_073_741_823)
    private String active;

    protected Brand() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getBrandName() {
        return brandName;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getSegmentName() {
        return segmentName;
    }

    public String getActive() {
        return active;
    }
}
