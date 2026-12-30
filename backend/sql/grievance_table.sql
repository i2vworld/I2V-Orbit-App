-- One-time DDL for a principal that has CREATE TABLE permission.
-- The Flyway runtime user (groundops_friend) has only CONNECT/INSERT/SELECT/UPDATE
-- in farmer-db-for-ground-ops and cannot create tables, so V7__grievance_feature.sql
-- creates dbo.Grievance only when the executing principal is permitted.
-- Run this script once with an admin/DBA login if V7 skipped the CREATE TABLE
-- (V7's feature/role-mapping inserts are idempotent and can be re-run afterwards).
-- The mobile grievance endpoints will fail with a database error until dbo.Grievance exists.

IF OBJECT_ID('dbo.Grievance', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Grievance (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        GrievanceLocalId NVARCHAR(64) NULL,
        UserName NVARCHAR(128) NULL,
        EmployeeName NVARCHAR(256) NULL,
        Category NVARCHAR(100) NULL,
        Subject NVARCHAR(200) NULL,
        Description NVARCHAR(MAX) NULL,
        Priority NVARCHAR(20) NULL,
        Status NVARCHAR(10) NULL,
        ResolutionRemarks NVARCHAR(MAX) NULL,
        SupervisorUserName NVARCHAR(128) NULL,
        CreatedBy NVARCHAR(128) NULL,
        CreatedDate NVARCHAR(40) NULL,
        UpdatedBy NVARCHAR(128) NULL,
        UpdatedDate NVARCHAR(40) NULL,
        TenantId NVARCHAR(64) NULL,
        TenantName NVARCHAR(200) NULL,
        L1Id NVARCHAR(80) NULL,
        L1Name NVARCHAR(200) NULL,
        L2Id NVARCHAR(80) NULL,
        L2Name NVARCHAR(200) NULL,
        L3Id NVARCHAR(80) NULL,
        L3Name NVARCHAR(200) NULL,
        L4Id NVARCHAR(80) NULL,
        L4Name NVARCHAR(200) NULL,
        L5Id NVARCHAR(80) NULL,
        L5Name NVARCHAR(200) NULL
    );
END;
