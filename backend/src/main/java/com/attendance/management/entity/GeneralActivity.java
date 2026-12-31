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
 * Read-only mapping of the existing dbo.GeneralActivities table.
 *
 * This legacy export stores every column as nullable text. Only the columns
 * needed by the Activities workspace are mapped; no insert/update/delete
 * method is exposed. Photo columns hold full image URLs served by the
 * GroundOps photo host.
 */
@Filter(name = "workspaceReadScope", condition = "lower(CreatedBy) in (:allowedUsers)")
@Entity
@Immutable
@Table(name = "GeneralActivities", schema = "dbo")
public class GeneralActivity {

    @Id
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "_id", nullable = false, length = 1_073_741_823)
    private String id;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Activity", length = 1_073_741_823)
    private String activityCode;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "ActivityValue", length = 1_073_741_823)
    private String activityValue;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GeneralActivityValue", length = 1_073_741_823)
    private String generalActivityValue;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Brand", length = 1_073_741_823)
    private String brand;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Crop", length = 1_073_741_823)
    private String crop;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "DateOfGeneralActivity", length = 1_073_741_823)
    private String dateOfGeneralActivity;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "CreatedDate", length = 1_073_741_823)
    private String createdDate;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Rating", length = 1_073_741_823)
    private String ratingText;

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
    @Column(name = "GeneralActivityVillage", length = 1_073_741_823)
    private String village;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Address", length = 1_073_741_823)
    private String address;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GeneralActivityRemarks", length = 1_073_741_823)
    private String remarks;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GeneralActivityFarmersCount", length = 1_073_741_823)
    private String growersText;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Expense", length = 1_073_741_823)
    private String expenseText;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "CreatedBy", length = 1_073_741_823)
    private String officerId;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Latitude", length = 1_073_741_823)
    private String latitude;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "Longitude", length = 1_073_741_823)
    private String longitude;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GeneralActivityPhoto1", length = 1_073_741_823)
    private String photo1;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GeneralActivityPhoto2", length = 1_073_741_823)
    private String photo2;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GeneralActivityPhoto3", length = 1_073_741_823)
    private String photo3;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GeneralActivityPhoto4", length = 1_073_741_823)
    private String photo4;

    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "GeneralActivityPhoto5", length = 1_073_741_823)
    private String photo5;

    /**
     * The source stores the rich payload (grower counts, brand and crop
     * arrays) only inside this JSON document; the flat mirror columns are
     * blank in this database.
     */
    @JdbcTypeCode(SqlTypes.NVARCHAR)
    @Column(name = "JsonData", length = 1_073_741_823)
    private String jsonData;

    protected GeneralActivity() {
        // Required by JPA.
    }

    public String getId() {
        return id;
    }

    public String getActivityCode() {
        return activityCode;
    }

    public String getActivityValue() {
        return activityValue;
    }

    public String getGeneralActivityValue() {
        return generalActivityValue;
    }

    public String getBrand() {
        return brand;
    }

    public String getCrop() {
        return crop;
    }

    public String getDateOfGeneralActivity() {
        return dateOfGeneralActivity;
    }

    public String getCreatedDate() {
        return createdDate;
    }

    public String getRatingText() {
        return ratingText;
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

    public String getVillage() {
        return village;
    }

    public String getAddress() {
        return address;
    }

    public String getRemarks() {
        return remarks;
    }

    public String getGrowersText() {
        return growersText;
    }

    public String getExpenseText() {
        return expenseText;
    }

    public String getOfficerId() {
        return officerId;
    }

    public String getLatitude() {
        return latitude;
    }

    public String getLongitude() {
        return longitude;
    }

    public String getPhoto1() {
        return photo1;
    }

    public String getPhoto2() {
        return photo2;
    }

    public String getPhoto3() {
        return photo3;
    }

    public String getPhoto4() {
        return photo4;
    }

    public String getPhoto5() {
        return photo5;
    }

    public String getJsonData() {
        return jsonData;
    }
}
