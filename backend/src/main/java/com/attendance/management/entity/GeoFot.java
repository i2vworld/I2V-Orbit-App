package com.attendance.management.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Read-only mapping of dbo.L5 (territory → FOT hierarchy level). */
@Entity
@Immutable
@Table(name = "L5", schema = "dbo")
public class GeoFot {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L1Name", length = 1_073_741_823)
    private String country;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L2Name", length = 1_073_741_823)
    private String unit;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L3Name", length = 1_073_741_823)
    private String squad;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L4Name", length = 1_073_741_823)
    private String parentName;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L5Name", length = 1_073_741_823)
    private String name;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "L5ErpCode", length = 1_073_741_823)
    private String code;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "IsActive", length = 1_073_741_823)
    private String active;

    protected GeoFot() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getCountry() {
        return country;
    }

    public String getUnit() {
        return unit;
    }

    public String getSquad() {
        return squad;
    }

    public String getParentName() {
        return parentName;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }

    public String getActive() {
        return active;
    }
}
