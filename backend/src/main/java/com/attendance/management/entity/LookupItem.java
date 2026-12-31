package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Read-only mapping of dbo.Lookup (the values of a lookup category). */
@Entity
@Immutable
@Table(name = "Lookup", schema = "dbo")
public class LookupItem {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LookupCategoryId", length = 1_073_741_823)
    private String categoryId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LookupCategoryName", length = 1_073_741_823)
    private String categoryName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ItemId", length = 1_073_741_823)
    private String itemId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "en", length = 1_073_741_823)
    private String value;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "IsActive", length = 1_073_741_823)
    private String active;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Prefix", length = 1_073_741_823)
    private String prefix;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "LangData", length = 1_073_741_823)
    private String langData;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "he", length = 1_073_741_823)
    private String hebrewValue;

    protected LookupItem() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getItemId() {
        return itemId;
    }

    public String getValue() {
        return value;
    }

    public String getActive() {
        return active;
    }

    public String getPrefix() {
        return prefix;
    }

    public String getLangData() {
        return langData;
    }

    public String getHebrewValue() {
        return hebrewValue;
    }
}
