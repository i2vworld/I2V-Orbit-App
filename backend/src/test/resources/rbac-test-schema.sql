CREATE SCHEMA IF NOT EXISTS dbo;

CREATE TABLE dbo.Tenants (
    _id VARCHAR(50) PRIMARY KEY,
    TenantId VARCHAR(50),
    TenantName VARCHAR(200)
);

CREATE TABLE dbo.Role (
    _id VARCHAR(50) PRIMARY KEY,
    RoleId VARCHAR(50),
    RoleName VARCHAR(200),
    IsActive VARCHAR(10),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200),
    HighestSalesAreaLevelAccessField VARCHAR(50),
    CreatedBy VARCHAR(100),
    CreatedDate VARCHAR(50),
    UpdatedBy VARCHAR(100),
    UpdatedDate VARCHAR(50)
);

CREATE TABLE dbo.Module (
    _id VARCHAR(50) PRIMARY KEY,
    ModuleId VARCHAR(50),
    ModuleName VARCHAR(200),
    IsActive VARCHAR(10),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200),
    CreatedBy VARCHAR(100),
    CreatedDate VARCHAR(50),
    UpdatedBy VARCHAR(100),
    UpdatedDate VARCHAR(50)
);

CREATE TABLE dbo.Feature (
    _id VARCHAR(50) PRIMARY KEY,
    FeatureId VARCHAR(50),
    AliasFeatureId VARCHAR(200),
    FeatureName VARCHAR(200),
    ModuleId VARCHAR(50),
    ModuleName VARCHAR(200),
    IsActive VARCHAR(10),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200),
    CreatedBy VARCHAR(100),
    CreatedDate VARCHAR(50),
    UpdatedBy VARCHAR(100),
    UpdatedDate VARCHAR(50)
);

CREATE TABLE dbo.RoleFeatureMapping (
    _id VARCHAR(50),
    RoleFeatureMappingId VARCHAR(50),
    RoleId VARCHAR(50),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200),
    FeatureId VARCHAR(50),
    AliasFeatureId VARCHAR(200),
    FeatureName VARCHAR(200),
    ModuleId VARCHAR(50),
    ModuleName VARCHAR(200),
    IsActive VARCHAR(10),
    Readonly VARCHAR(10),
    IsSync VARCHAR(10),
    CreatedBy VARCHAR(100),
    CreatedDate VARCHAR(50),
    UpdatedBy VARCHAR(100),
    UpdatedDate VARCHAR(50),
    SyncDate VARCHAR(50)
);

CREATE TABLE dbo.UserFeatureMapping (
    _id VARCHAR(50),
    UserFeatureMappingId VARCHAR(50),
    UserName VARCHAR(100),
    RoleId VARCHAR(50),
    RoleName VARCHAR(200),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200),
    FeatureId VARCHAR(50),
    AliasFeatureId VARCHAR(200),
    FeatureName VARCHAR(200),
    ModuleId VARCHAR(50),
    ModuleName VARCHAR(200),
    IsActive VARCHAR(10),
    IsSync VARCHAR(10),
    CreatedBy VARCHAR(100),
    CreatedDate VARCHAR(50),
    UpdatedBy VARCHAR(100),
    UpdatedDate VARCHAR(50),
    SyncDate VARCHAR(50)
);

CREATE TABLE dbo.UserDetails (
    _id VARCHAR(50) PRIMARY KEY,
    UserName VARCHAR(100),
    FirstName VARCHAR(200),
    LastName VARCHAR(200),
    RoleId VARCHAR(50),
    RoleName VARCHAR(200),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200),
    IsActive VARCHAR(10),
    IsSuperUser VARCHAR(10)
);
