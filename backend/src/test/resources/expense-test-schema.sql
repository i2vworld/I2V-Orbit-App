CREATE SCHEMA IF NOT EXISTS dbo;

CREATE ALIAS IF NOT EXISTS ISJSON FOR "com.attendance.management.service.ExpenseTestSqlFunctions.isJson";
CREATE ALIAS IF NOT EXISTS JSON_VALUE FOR "com.attendance.management.service.ExpenseTestSqlFunctions.jsonValue";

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

CREATE TABLE dbo.LookupCategory (
    _id VARCHAR(50) PRIMARY KEY,
    LookupCategoryId VARCHAR(100),
    LookupCategoryName VARCHAR(200),
    IsActive VARCHAR(10),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200),
    CreatedBy VARCHAR(100),
    CreatedDate VARCHAR(50),
    UpdatedBy VARCHAR(100),
    UpdatedDate VARCHAR(50)
);

CREATE TABLE dbo.Lookup (
    _id VARCHAR(50) PRIMARY KEY,
    LookupCategoryId VARCHAR(100),
    LookupCategoryName VARCHAR(200),
    ItemId VARCHAR(100),
    en VARCHAR(200),
    LangData VARCHAR(1000),
    IsActive VARCHAR(10),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200),
    CreatedBy VARCHAR(100),
    CreatedDate VARCHAR(50),
    UpdatedBy VARCHAR(100),
    UpdatedDate VARCHAR(50)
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
    L1Id VARCHAR(50), L1Name VARCHAR(200),
    L2Id VARCHAR(50), L2Name VARCHAR(200),
    L3Id VARCHAR(50), L3Name VARCHAR(200),
    L4Id VARCHAR(50), L4Name VARCHAR(200),
    L5Id VARCHAR(50), L5Name VARCHAR(200),
    SupervisorId VARCHAR(100),
    IsActive VARCHAR(10)
);

CREATE TABLE dbo.ExpenseMaster (
    _id VARCHAR(50) PRIMARY KEY,
    TenantId VARCHAR(50),
    ExpenseTypeId VARCHAR(50),
    ExpenseType VARCHAR(2000),
    ExpenseSubTypeId VARCHAR(50),
    ExpenseSubType VARCHAR(2000)
);

CREATE TABLE dbo.GeneralActivities (
    _id VARCHAR(50) PRIMARY KEY,
    GeneralLocalId VARCHAR(100),
    Activity VARCHAR(100),
    ActivityValue VARCHAR(200),
    GeneralActivity VARCHAR(100),
    GeneralActivityValue VARCHAR(200),
    DateOfGeneralActivity VARCHAR(50),
    BrandValue VARCHAR(200),
    CropValue VARCHAR(200),
    GeneralActivityVillage VARCHAR(200),
    GeneralActivityFarmersCount VARCHAR(50),
    GeneralActivityRemarks VARCHAR(1000),
    JsonData VARCHAR(4000),
    CreatedBy VARCHAR(100),
    TenantId VARCHAR(50),
    Status VARCHAR(50)
);

CREATE TABLE dbo.Expense (
    _id VARCHAR(50) PRIMARY KEY,
    ExpenseLocalId VARCHAR(100),
    UserName VARCHAR(100),
    FirstName VARCHAR(200),
    ExpenseType VARCHAR(200),
    ExpenseTypeId VARCHAR(50),
    ExpenseAmount VARCHAR(50),
    TotalExpenseAmount VARCHAR(50),
    CorrectedTotalExpenseAmount VARCHAR(50),
    ExpenseClaimedOn VARCHAR(50),
    ExpenseApprovalstatus VARCHAR(10),
    ExpenseRemarks VARCHAR(1000),
    SupervisorUserName VARCHAR(100),
    ExpenseList VARCHAR(20000),
    Activity VARCHAR(100),
    ActivityValue VARCHAR(200),
    GeneralActivity VARCHAR(100),
    GeneralActivityValue VARCHAR(200),
    ActivityLocalId VARCHAR(100),
    ActivityType VARCHAR(200),
    ActivityDetails VARCHAR(4000),
    DateOfGeneralActivity VARCHAR(50),
    GeneralActivityVillage VARCHAR(200),
    GeneralActivityFarmersCount VARCHAR(50),
    GeneralActivityRemarks VARCHAR(1000),
    TotalAcres VARCHAR(50),
    BrandValue VARCHAR(200),
    CropValue VARCHAR(200),
    Month VARCHAR(10),
    Year VARCHAR(10),
    MonthYear VARCHAR(20),
    TotalBillProof1 VARCHAR(1000),
    TotalBillProof2 VARCHAR(1000),
    TotalBillProof3 VARCHAR(1000),
    ExpenseProof1 VARCHAR(1000),
    ExpenseProof2 VARCHAR(1000),
    ApprovalHistory VARCHAR(10000),
    ApprovalRemarks VARCHAR(1000),
    ApprovedBy VARCHAR(200),
    ApprovedDate VARCHAR(50),
    CreatedBy VARCHAR(100),
    CreatedDate VARCHAR(50),
    LocalCreatedDate VARCHAR(50),
    UpdatedBy VARCHAR(100),
    UpdatedDate VARCHAR(50),
    L1Id VARCHAR(50), L1Name VARCHAR(200),
    L2Id VARCHAR(50), L2Name VARCHAR(200),
    L3Id VARCHAR(50), L3Name VARCHAR(200),
    L4Id VARCHAR(50), L4Name VARCHAR(200),
    L5Id VARCHAR(50), L5Name VARCHAR(200),
    TenantId VARCHAR(50),
    TenantName VARCHAR(200)
);
