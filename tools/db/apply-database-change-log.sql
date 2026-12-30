-- ============================================================================
-- FarmerDB change-log table + record of GroundOps / I2V Orbit database changes
--
-- Run once as a database administrator / DDL-capable login on:
--   farmer-db-for-ground-ops (or the production equivalent)
--
-- The normal application login (groundops_friend) cannot CREATE TABLE, so this
-- script must be run by a DBA. The script is idempotent: re-running it keeps
-- the existing table and skips change keys that are already recorded.
-- ============================================================================

SET XACT_ABORT ON;

IF OBJECT_ID('dbo.FarmerDbChangeLog', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.FarmerDbChangeLog (
        ChangeId INT IDENTITY(1, 1) NOT NULL
            CONSTRAINT PK_FarmerDbChangeLog PRIMARY KEY,
        ChangeKey NVARCHAR(120) NOT NULL
            CONSTRAINT UQ_FarmerDbChangeLog_ChangeKey UNIQUE,
        RecordedOn DATETIME2(0) NOT NULL
            CONSTRAINT DF_FarmerDbChangeLog_RecordedOn DEFAULT (SYSUTCDATETIME()),
        RecordedBy NVARCHAR(128) NOT NULL
            CONSTRAINT DF_FarmerDbChangeLog_RecordedBy DEFAULT (SUSER_SNAME()),
        ChangeType NVARCHAR(40) NOT NULL,
        ObjectName NVARCHAR(240) NOT NULL,
        TablesAdded NVARCHAR(2000) NULL,
        ChangeDescription NVARCHAR(1200) NOT NULL,
        ScriptPath NVARCHAR(400) NULL,
        VerificationQuery NVARCHAR(MAX) NULL,
        Status NVARCHAR(30) NOT NULL
            CONSTRAINT DF_FarmerDbChangeLog_Status DEFAULT (N'APPLIED'),
        Notes NVARCHAR(1200) NULL
    );
END;
GO

BEGIN TRANSACTION;

IF NOT EXISTS (SELECT 1 FROM dbo.FarmerDbChangeLog WHERE ChangeKey = N'SSO_FLYWAY_V1_V6')
INSERT INTO dbo.FarmerDbChangeLog
    (ChangeKey, ChangeType, ObjectName, TablesAdded, ChangeDescription, ScriptPath,
     VerificationQuery, Status, Notes)
VALUES
    (N'SSO_FLYWAY_V1_V6',
     N'SCHEMA_FLYWAY',
     N'dbo.sso_* / dbo.oauth2_* + dbo.sso_flyway_schema_history',
     N'sso_flyway_schema_history, sso_users, sso_user_credentials, sso_applications, sso_oauth_clients, sso_client_redirect_uris, sso_roles, sso_permissions, sso_role_permissions, sso_user_roles, sso_user_application_access, sso_sessions, sso_refresh_tokens, sso_login_history, sso_audit_logs, sso_password_history, sso_password_reset_tokens, sso_mfa_settings, sso_mfa_recovery_codes, sso_external_identity_mapping, sso_signing_key_metadata, sso_security_policies, sso_migration_runs, oauth2_registered_client, oauth2_authorization, oauth2_authorization_consent',
     N'Embedded SSO/OAuth schema created and updated by Flyway migrations V1 through V6.',
     N'backend/src/main/resources/db/sso-migration/V1..V6',
     N'SELECT COUNT(*) AS successful_versions FROM dbo.sso_flyway_schema_history WHERE success = 1; -- expect 7 (baseline 0 + V1..V6)',
     N'APPLIED',
     N'Do not delete or edit dbo.sso_flyway_schema_history. Flyway owns this schema; keep FLYWAY_ENABLED=true and FLYWAY_TABLE=sso_flyway_schema_history.');

IF NOT EXISTS (SELECT 1 FROM dbo.FarmerDbChangeLog WHERE ChangeKey = N'ADVANCE_TABLES_V1')
INSERT INTO dbo.FarmerDbChangeLog
    (ChangeKey, ChangeType, ObjectName, TablesAdded, ChangeDescription, ScriptPath,
     VerificationQuery, Status, Notes)
VALUES
    (N'ADVANCE_TABLES_V1',
     N'SCHEMA_ADDITIVE',
     N'dbo.AdvanceEvents, AdvanceVendors, AdvanceEventFiles, AdvanceEventActions, AdvanceEventDisbursements, AdvanceVendorPayments, AdvanceVendorPaymentActivities',
     N'dbo.AdvanceEvents, dbo.AdvanceVendors, dbo.AdvanceEventFiles, dbo.AdvanceEventActions, dbo.AdvanceEventDisbursements, dbo.AdvanceVendorPayments, dbo.AdvanceVendorPaymentActivities',
     N'Added the seven Advances workflow tables, supporting indexes and CRUD grants to groundops_friend.',
     N'tools/advances/apply-advances-schema.sql',
     N'SELECT COUNT(*) AS advance_tables FROM sys.tables WHERE name IN (''AdvanceEvents'',''AdvanceVendors'',''AdvanceEventFiles'',''AdvanceEventActions'',''AdvanceEventDisbursements'',''AdvanceVendorPayments'',''AdvanceVendorPaymentActivities''); -- expect 7',
     N'APPLIED',
     N'The legacy dbo.Advances table is a pre-existing source table and is not part of this module.');

IF NOT EXISTS (SELECT 1 FROM dbo.FarmerDbChangeLog WHERE ChangeKey = N'SUPPLY_REQUESTS_V1')
INSERT INTO dbo.FarmerDbChangeLog
    (ChangeKey, ChangeType, ObjectName, TablesAdded, ChangeDescription, ScriptPath,
     VerificationQuery, Status, Notes)
VALUES
    (N'SUPPLY_REQUESTS_V1',
     N'SCHEMA_ADDITIVE',
     N'dbo.SupplyRequests',
     N'dbo.SupplyRequests',
     N'Added the HO Supplies request table with identity id, request_date index, total_qty check constraint and SELECT/INSERT/UPDATE grants to groundops_friend.',
     N'docs/DATABASE_CHANGES.md (Section 3.3)',
     N'SELECT COUNT(*) AS supply_columns FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = ''SupplyRequests''; -- expect 9',
     N'APPLIED',
     N'App login does not need DELETE on dbo.SupplyRequests.');

IF NOT EXISTS (SELECT 1 FROM dbo.FarmerDbChangeLog WHERE ChangeKey = N'VENDOR_PROFILE_JSON_V1')
INSERT INTO dbo.FarmerDbChangeLog
    (ChangeKey, ChangeType, ObjectName, TablesAdded, ChangeDescription, ScriptPath,
     VerificationQuery, Status, Notes)
VALUES
    (N'VENDOR_PROFILE_JSON_V1',
     N'DATA_FORMAT_NO_DDL',
     N'dbo.Vendors.__mongo_raw',
     NULL,
     N'Vendor service, contact, bank and tax fields are stored as versioned JSON (__vendorProfileVersion=1) in existing __mongo_raw. No columns added or altered. Legacy Mongo-shell raw text is preserved under legacyRaw when a legacy row is edited. Bank account number + IFSC pair is app-enforced unique across vendors; duplicate add/edit is rejected.',
     N'backend/src/main/java/com/attendance/management/service/AdminVendorService.java',
     N'SELECT COUNT(*) AS total, SUM(CASE WHEN ISJSON(__mongo_raw)=1 AND JSON_VALUE(__mongo_raw, ''$."__vendorProfileVersion"'') IS NOT NULL THEN 1 ELSE 0 END) AS extended_profiles FROM dbo.Vendors;',
     N'ACTIVE',
     N'Required permissions on dbo.Vendors: SELECT, INSERT, UPDATE. No ALTER TABLE required. Bank account number + IFSC is enforced unique in the app; existing vendor must be reused for bills.');

IF NOT EXISTS (SELECT 1 FROM dbo.FarmerDbChangeLog WHERE ChangeKey = N'VENDOR_OM_LOCATION_SCOPE_V1')
INSERT INTO dbo.FarmerDbChangeLog
    (ChangeKey, ChangeType, ObjectName, TablesAdded, ChangeDescription, ScriptPath,
     VerificationQuery, Status, Notes)
VALUES
    (N'VENDOR_OM_LOCATION_SCOPE_V1',
     N'READ_ONLY_SOURCE',
     N'dbo.UserAccessControlMapping.SalesArea; dbo.UserDetails L2Name/L3Name/L4Name',
     NULL,
     N'Operations Manager vendor location is read from existing UserDetails geo columns or active UserAccessControlMapping.SalesArea IDs (L2/L3/L4). No database structure or data change was made for this feature.',
     N'docs/DATABASE_CHANGES.md (Section 3.5)',
     N'SELECT UserName, IsActive, SalesArea FROM dbo.UserAccessControlMapping WHERE RoleName = ''Operations Manager'';',
     N'READ_ONLY',
     N'To auto-fill a single squad/territory, maintain the OM SalesArea/L4 mapping in source data. Current dev OMs have no territory mapped.');

IF NOT EXISTS (SELECT 1 FROM dbo.FarmerDbChangeLog WHERE ChangeKey = N'RBAC_FO_SUPERVISOR_MAPPING_20261208')
INSERT INTO dbo.FarmerDbChangeLog
    (ChangeKey, ChangeType, ObjectName, TablesAdded, ChangeDescription, ScriptPath,
     VerificationQuery, Status, Notes)
VALUES
    (N'RBAC_FO_SUPERVISOR_MAPPING_20261208',
     N'DATA_UPDATE',
     N'dbo.UserDetails.SupervisorId / SupervisorName',
     NULL,
     N'Applied the FO -> Supervisor reporting mapping to active Field Officer rows (479 mapping rows in the script; 466 of 622 active FOs have a supervisor at audit time).',
     N'tools/rbac/apply-fo-supervisor-mapping-appuser.sql (or apply-fo-supervisor-mapping.sql for DBA + backup)',
     N'SELECT COUNT(*) AS active_fos_with_supervisor FROM dbo.UserDetails WHERE LTRIM(RTRIM(ISNULL(IsActive,''''))) IN (''1'',''true'',''yes'') AND LTRIM(RTRIM(ISNULL(RoleName,''''))) = ''Field Officer'' AND NULLIF(LTRIM(RTRIM(SupervisorId)),'''') IS NOT NULL;',
     N'APPLIED',
     N'Verification script: tools/rbac/verify-fo-supervisor-mapping.sql. The optional backup table UserDetails_SupervisorBackup_20261208 is not present in dev DB.');

IF NOT EXISTS (SELECT 1 FROM dbo.FarmerDbChangeLog WHERE ChangeKey = N'FARMERDB_CHANGE_LOG_TABLE_V1')
INSERT INTO dbo.FarmerDbChangeLog
    (ChangeKey, ChangeType, ObjectName, TablesAdded, ChangeDescription, ScriptPath,
     VerificationQuery, Status, Notes)
VALUES
    (N'FARMERDB_CHANGE_LOG_TABLE_V1',
     N'SCHEMA_AUDIT',
     N'dbo.FarmerDbChangeLog',
     N'dbo.FarmerDbChangeLog',
     N'Created the database change-log table and recorded the GroundOps/I2V Orbit database changes with verification queries.',
     N'tools/db/apply-database-change-log.sql',
     N'SELECT COUNT(*) AS logged_changes FROM dbo.FarmerDbChangeLog;',
     N'APPLIED',
     N'Viewable by groundops_friend with SELECT; changes are inserted only by a DBA script.');

IF NOT EXISTS (SELECT 1 FROM dbo.FarmerDbChangeLog WHERE ChangeKey = N'TEST_DATA_REVIEW_20261223')
INSERT INTO dbo.FarmerDbChangeLog
    (ChangeKey, ChangeType, ObjectName, TablesAdded, ChangeDescription, ScriptPath,
     VerificationQuery, Status, Notes)
VALUES
    (N'TEST_DATA_REVIEW_20261223',
     N'TEST_DATA_REVIEW',
     N'dbo.AdvanceEvents (ADV-2026-00001..00004); dbo.SupplyRequests id=2',
     NULL,
     N'Development verification left four test-titled AdvanceEvents and one notification-test SupplyRequests row. Review before creating a clean production dump; cleanup SQL is in docs/DATABASE_CHANGES.md Section 5.3.',
     N'docs/DATABASE_CHANGES.md Section 5',
     N'SELECT COUNT(*) AS test_events FROM dbo.AdvanceEvents WHERE EventCode IN (''ADV-2026-00001'',''ADV-2026-00002'',''ADV-2026-00003'',''ADV-2026-00004'') AND Title LIKE ''Test%''; -- expected 4 until cleaned',
     N'OPTIONAL_REVIEW',
     N'Vendors table has 311 rows and 0 extended profiles; no vendor test row was left behind.');

COMMIT TRANSACTION;
GO

IF DATABASE_PRINCIPAL_ID('groundops_friend') IS NOT NULL
BEGIN
    GRANT SELECT ON dbo.FarmerDbChangeLog TO groundops_friend;
END;
GO

SELECT ChangeId, ChangeKey, ChangeType, ObjectName, TablesAdded, Status, RecordedOn
FROM dbo.FarmerDbChangeLog
ORDER BY ChangeId;
GO
