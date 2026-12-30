-- GroundOps mobile Grievance module.
-- Additive and idempotent: creates dbo.Grievance (when missing) and registers
-- the FT0100 "Grievance" feature with role grants for Field Officer,
-- Supervisor, Operations Manager and Admin. Legacy RBAC columns are text and
-- nullable, so the inserts list the shared columns explicitly.

-- The runtime principal (groundops_friend) has DML grants only and cannot
-- CREATE TABLE. The permission guard keeps Flyway from failing startup when
-- the table is created separately by a DBA (see backend/sql/grievance_table.sql)
-- or when CREATE TABLE is granted before this migration runs.
IF OBJECT_ID('dbo.Grievance', 'U') IS NULL
   AND ISNULL(HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'CREATE TABLE'), 0) = 1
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

IF NOT EXISTS (SELECT 1 FROM dbo.Feature WHERE FeatureId = 'FT0100')
BEGIN
    INSERT INTO dbo.Feature
        (_id, AliasFeatureId, CreatedBy, CreatedDate, FeatureId, FeatureName, IsActive, IsSync,
         ModuleId, ModuleName, SyncDate, TenantId, TenantName, UpdatedBy, UpdatedDate)
    VALUES
        ('861801340638047700', 'GRIEVANCE', 'Admin', '2026-12-30T10:00:00.000+0000',
         'FT0100', 'Grievance', '1', '0', 'MO0001', 'Mobile',
         '0001-01-01T00:00:00.000+0000', 'TE000001', 'DIBBLE TECH PVT LTD',
         NULL, '0001-01-01T00:00:00.000+0000');
END;

IF EXISTS (SELECT 1 FROM dbo.Feature WHERE FeatureId = 'FT0100')
BEGIN
    -- Field Officer (required for mobile field users such as TestFO).
    IF EXISTS (SELECT 1 FROM dbo.Role WHERE RoleId = 'RL000002')
       AND NOT EXISTS (SELECT 1 FROM dbo.RoleFeatureMapping
                       WHERE RoleId = 'RL000002' AND FeatureId = 'FT0100')
       AND NOT EXISTS (SELECT 1 FROM dbo.RoleFeatureMapping
                       WHERE RoleFeatureMappingId = 'RFM5741')
    BEGIN
        INSERT INTO dbo.RoleFeatureMapping
            (_id, AliasFeatureId, CreatedBy, CreatedDate, FeatureId, FeatureName, IsActive,
             IsSync, ModuleId, ModuleName, Readonly, RoleFeatureMappingId, RoleId, SyncDate,
             TenantId, TenantName, UpdatedBy, UpdatedDate)
        VALUES
            ('971501134341860751', 'GRIEVANCE', 'Admin', '2026-12-30T10:00:00.000+0000',
             'FT0100', 'Grievance', '1', '0', 'MO0001', 'Mobile', '0', 'RFM5741', 'RL000002',
             '0001-01-01T00:00:00.000+0000', 'TE000001', 'DIBBLE TECH PVT LTD',
             NULL, '0001-01-01T00:00:00.000+0000');
    END;

    -- Supervisor.
    IF EXISTS (SELECT 1 FROM dbo.Role WHERE RoleId = 'RL000003')
       AND NOT EXISTS (SELECT 1 FROM dbo.RoleFeatureMapping
                       WHERE RoleId = 'RL000003' AND FeatureId = 'FT0100')
       AND NOT EXISTS (SELECT 1 FROM dbo.RoleFeatureMapping
                       WHERE RoleFeatureMappingId = 'RFM5742')
    BEGIN
        INSERT INTO dbo.RoleFeatureMapping
            (_id, AliasFeatureId, CreatedBy, CreatedDate, FeatureId, FeatureName, IsActive,
             IsSync, ModuleId, ModuleName, Readonly, RoleFeatureMappingId, RoleId, SyncDate,
             TenantId, TenantName, UpdatedBy, UpdatedDate)
        VALUES
            ('971501134341860752', 'GRIEVANCE', 'Admin', '2026-12-30T10:00:00.000+0000',
             'FT0100', 'Grievance', '1', '0', 'MO0001', 'Mobile', '0', 'RFM5742', 'RL000003',
             '0001-01-01T00:00:00.000+0000', 'TE000001', 'DIBBLE TECH PVT LTD',
             NULL, '0001-01-01T00:00:00.000+0000');
    END;

    -- Operations Manager.
    IF EXISTS (SELECT 1 FROM dbo.Role WHERE RoleId = 'RL000004')
       AND NOT EXISTS (SELECT 1 FROM dbo.RoleFeatureMapping
                       WHERE RoleId = 'RL000004' AND FeatureId = 'FT0100')
       AND NOT EXISTS (SELECT 1 FROM dbo.RoleFeatureMapping
                       WHERE RoleFeatureMappingId = 'RFM5743')
    BEGIN
        INSERT INTO dbo.RoleFeatureMapping
            (_id, AliasFeatureId, CreatedBy, CreatedDate, FeatureId, FeatureName, IsActive,
             IsSync, ModuleId, ModuleName, Readonly, RoleFeatureMappingId, RoleId, SyncDate,
             TenantId, TenantName, UpdatedBy, UpdatedDate)
        VALUES
            ('971501134341860753', 'GRIEVANCE', 'Admin', '2026-12-30T10:00:00.000+0000',
             'FT0100', 'Grievance', '1', '0', 'MO0001', 'Mobile', '0', 'RFM5743', 'RL000004',
             '0001-01-01T00:00:00.000+0000', 'TE000001', 'DIBBLE TECH PVT LTD',
             NULL, '0001-01-01T00:00:00.000+0000');
    END;

    -- Admin.
    IF EXISTS (SELECT 1 FROM dbo.Role WHERE RoleId = 'RL000006')
       AND NOT EXISTS (SELECT 1 FROM dbo.RoleFeatureMapping
                       WHERE RoleId = 'RL000006' AND FeatureId = 'FT0100')
       AND NOT EXISTS (SELECT 1 FROM dbo.RoleFeatureMapping
                       WHERE RoleFeatureMappingId = 'RFM5744')
    BEGIN
        INSERT INTO dbo.RoleFeatureMapping
            (_id, AliasFeatureId, CreatedBy, CreatedDate, FeatureId, FeatureName, IsActive,
             IsSync, ModuleId, ModuleName, Readonly, RoleFeatureMappingId, RoleId, SyncDate,
             TenantId, TenantName, UpdatedBy, UpdatedDate)
        VALUES
            ('971501134341860754', 'GRIEVANCE', 'Admin', '2026-12-30T10:00:00.000+0000',
             'FT0100', 'Grievance', '1', '0', 'MO0001', 'Mobile', '0', 'RFM5744', 'RL000006',
             '0001-01-01T00:00:00.000+0000', 'TE000001', 'DIBBLE TECH PVT LTD',
             NULL, '0001-01-01T00:00:00.000+0000');
    END;
END;
