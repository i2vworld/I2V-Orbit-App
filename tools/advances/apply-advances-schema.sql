-- ============================================================================
-- I2V Orbit — Event Advances schema
--
-- Run this once as an Azure SQL / SQL Server database administrator in the
-- GroundOps database (farmer-db-for-ground-ops). The application login
-- (groundops_friend) is read-only and cannot create tables.
--
-- This script only ADDS new dbo.Advance* tables and permissions to the app
-- login. It does not change any existing table or existing record.
-- ============================================================================

SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID('dbo.AdvanceEvents', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceEvents (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        EventCode NVARCHAR(32) NOT NULL,
        Title NVARCHAR(200) NOT NULL,
        Purpose NVARCHAR(1000) NULL,
        FotId NVARCHAR(120) NULL,
        FotName NVARCHAR(200) NULL,
        TerritoryName NVARCHAR(200) NULL,
        SquadName NVARCHAR(200) NULL,
        UnitName NVARCHAR(200) NULL,
        StartDate DATE NULL,
        EndDate DATE NULL,
        RequestedAmount DECIMAL(18, 2) NULL,
        ApprovedAmount DECIMAL(18, 2) NULL,
        TotalDisbursed DECIMAL(18, 2) NOT NULL CONSTRAINT DF_AdvanceEvents_TotalDisbursed DEFAULT (0),
        TotalPaidToVendors DECIMAL(18, 2) NOT NULL CONSTRAINT DF_AdvanceEvents_TotalPaid DEFAULT (0),
        Status NVARCHAR(32) NOT NULL,
        CreatedBy NVARCHAR(120) NOT NULL,
        CreatedByName NVARCHAR(200) NOT NULL,
        CreatedOn DATETIME2 NOT NULL,
        SubmittedOn DATETIME2 NULL,
        ApprovedOn DATETIME2 NULL,
        ApprovedBy NVARCHAR(120) NULL,
        ApprovedByName NVARCHAR(200) NULL,
        SettlementSubmittedOn DATETIME2 NULL,
        SettlementRemarks NVARCHAR(1000) NULL,
        ClosedOn DATETIME2 NULL,
        ClosedBy NVARCHAR(120) NULL,
        ClosedByName NVARCHAR(200) NULL,
        UpdatedOn DATETIME2 NULL,
        UpdatedBy NVARCHAR(120) NULL
    );

    CREATE UNIQUE INDEX UX_AdvanceEvents_EventCode ON dbo.AdvanceEvents (EventCode);
    CREATE INDEX IX_AdvanceEvents_CreatedBy_Status ON dbo.AdvanceEvents (CreatedBy, Status);
    CREATE INDEX IX_AdvanceEvents_Status ON dbo.AdvanceEvents (Status);
END;

IF OBJECT_ID('dbo.AdvanceVendors', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceVendors (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        Name NVARCHAR(200) NOT NULL,
        Mobile NVARCHAR(30) NULL,
        Gstin NVARCHAR(40) NULL,
        CreatedBy NVARCHAR(120) NOT NULL,
        CreatedOn DATETIME2 NOT NULL,
        IsActive BIT NOT NULL CONSTRAINT DF_AdvanceVendors_IsActive DEFAULT (1)
    );

    CREATE INDEX IX_AdvanceVendors_Name ON dbo.AdvanceVendors (Name);
END;

IF OBJECT_ID('dbo.AdvanceEventFiles', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceEventFiles (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        EventId NVARCHAR(64) NOT NULL,
        PaymentId NVARCHAR(64) NULL,
        Kind NVARCHAR(20) NOT NULL,
        FileName NVARCHAR(260) NOT NULL,
        ContentType NVARCHAR(120) NOT NULL,
        SizeBytes BIGINT NOT NULL,
        FileData VARBINARY(MAX) NOT NULL,
        UploadedBy NVARCHAR(120) NOT NULL,
        UploadedOn DATETIME2 NOT NULL
    );

    CREATE INDEX IX_AdvanceEventFiles_EventId ON dbo.AdvanceEventFiles (EventId, Kind);
    CREATE INDEX IX_AdvanceEventFiles_PaymentId ON dbo.AdvanceEventFiles (PaymentId);
END;

IF OBJECT_ID('dbo.AdvanceEventActions', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceEventActions (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        ActionSeq BIGINT IDENTITY(1,1) NOT NULL,
        EventId NVARCHAR(64) NOT NULL,
        Action NVARCHAR(40) NOT NULL,
        FromStatus NVARCHAR(32) NULL,
        ToStatus NVARCHAR(32) NULL,
        ByUserName NVARCHAR(120) NOT NULL,
        ByName NVARCHAR(200) NOT NULL,
        OnDate DATETIME2 NOT NULL,
        Remarks NVARCHAR(1000) NULL
    );

    CREATE INDEX IX_AdvanceEventActions_EventId ON dbo.AdvanceEventActions (EventId, ActionSeq);
END;

IF OBJECT_ID('dbo.AdvanceEventDisbursements', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceEventDisbursements (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        EventId NVARCHAR(64) NOT NULL,
        Amount DECIMAL(18, 2) NOT NULL,
        DisbursedOn DATE NOT NULL,
        PaymentMode NVARCHAR(40) NOT NULL,
        ReferenceNo NVARCHAR(120) NULL,
        ReceivedBy NVARCHAR(120) NOT NULL,
        ReceivedByName NVARCHAR(200) NOT NULL,
        Remarks NVARCHAR(500) NULL,
        RecordedBy NVARCHAR(120) NOT NULL,
        RecordedByName NVARCHAR(200) NOT NULL,
        RecordedOn DATETIME2 NOT NULL
    );

    CREATE INDEX IX_AdvanceEventDisbursements_EventId ON dbo.AdvanceEventDisbursements (EventId, RecordedOn);
END;

IF OBJECT_ID('dbo.AdvanceVendorPayments', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceVendorPayments (
        _id NVARCHAR(64) NOT NULL PRIMARY KEY,
        EventId NVARCHAR(64) NOT NULL,
        VendorId NVARCHAR(64) NULL,
        VendorName NVARCHAR(200) NOT NULL,
        VendorMobile NVARCHAR(30) NULL,
        VendorGstin NVARCHAR(40) NULL,
        Amount DECIMAL(18, 2) NOT NULL,
        PaymentDate DATE NOT NULL,
        PaymentMode NVARCHAR(40) NOT NULL,
        ReferenceNo NVARCHAR(120) NULL,
        BillNumber NVARCHAR(120) NOT NULL,
        BillDate DATE NOT NULL,
        GstIncluded BIT NOT NULL CONSTRAINT DF_AdvanceVendorPayments_Gst DEFAULT (0),
        Remarks NVARCHAR(500) NULL,
        RecordedBy NVARCHAR(120) NOT NULL,
        RecordedByName NVARCHAR(200) NOT NULL,
        RecordedOn DATETIME2 NOT NULL
    );

    CREATE INDEX IX_AdvanceVendorPayments_EventId ON dbo.AdvanceVendorPayments (EventId, RecordedOn);
END;

IF OBJECT_ID('dbo.AdvanceVendorPaymentActivities', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.AdvanceVendorPaymentActivities (
        PaymentId NVARCHAR(64) NOT NULL,
        EventId NVARCHAR(64) NOT NULL,
        ActivityId NVARCHAR(64) NOT NULL,
        ActivityDate DATE NULL,
        ActivityLabel NVARCHAR(300) NOT NULL,
        ActivityDetail NVARCHAR(500) NULL,
        CONSTRAINT PK_AdvanceVendorPaymentActivities PRIMARY KEY (PaymentId, ActivityId)
    );

    CREATE INDEX IX_AdvanceVendorPaymentActivities_EventId ON dbo.AdvanceVendorPaymentActivities (EventId);
END;

-- Allow the application SQL login to read and maintain the new workflow tables.
IF DATABASE_PRINCIPAL_ID('groundops_friend') IS NOT NULL
BEGIN
    EXEC(N'GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceEvents TO groundops_friend;');
    EXEC(N'GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceVendors TO groundops_friend;');
    EXEC(N'GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceEventFiles TO groundops_friend;');
    EXEC(N'GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceEventActions TO groundops_friend;');
    EXEC(N'GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceEventDisbursements TO groundops_friend;');
    EXEC(N'GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceVendorPayments TO groundops_friend;');
    EXEC(N'GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.AdvanceVendorPaymentActivities TO groundops_friend;');
END;

COMMIT TRANSACTION;

SELECT 'AdvanceEvents' AS TableName, COUNT(*) AS Rows FROM dbo.AdvanceEvents
UNION ALL SELECT 'AdvanceVendors', COUNT(*) FROM dbo.AdvanceVendors
UNION ALL SELECT 'AdvanceEventFiles', COUNT(*) FROM dbo.AdvanceEventFiles
UNION ALL SELECT 'AdvanceEventActions', COUNT(*) FROM dbo.AdvanceEventActions
UNION ALL SELECT 'AdvanceEventDisbursements', COUNT(*) FROM dbo.AdvanceEventDisbursements
UNION ALL SELECT 'AdvanceVendorPayments', COUNT(*) FROM dbo.AdvanceVendorPayments
UNION ALL SELECT 'AdvanceVendorPaymentActivities', COUNT(*) FROM dbo.AdvanceVendorPaymentActivities;
