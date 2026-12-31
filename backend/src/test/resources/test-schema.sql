CREATE SCHEMA IF NOT EXISTS dbo;

CREATE TABLE dbo.Attendence (
    _id VARCHAR(50) NOT NULL PRIMARY KEY,
    Date VARCHAR(20),
    AttendenceStatus VARCHAR(50),
    PunchInTime VARCHAR(50),
    PunchOutTime VARCHAR(50),
    PunchInLatitude VARCHAR(50),
    PunchInLongitude VARCHAR(50),
    PunchOutLatitude VARCHAR(50),
    PunchOutLongitude VARCHAR(50),
    Duration VARCHAR(50),
    UserName VARCHAR(50),
    UserFirstName VARCHAR(100),
    AttendenceLocalId VARCHAR(50),
    L1Id VARCHAR(50),
    L1Name VARCHAR(100),
    L2Id VARCHAR(50),
    L2Name VARCHAR(100),
    L3Id VARCHAR(50),
    L3Name VARCHAR(100),
    L4Id VARCHAR(50),
    L4Name VARCHAR(100),
    L5Id VARCHAR(50),
    L5Name VARCHAR(100),
    NightHalt VARCHAR(20),
    Kilometers VARCHAR(50),
    ApprovedKilometers VARCHAR(50)
);

CREATE TABLE dbo.AttendenceTickets (
    _id VARCHAR(50) NOT NULL PRIMARY KEY,
    ApprovedBy VARCHAR(50),
    ApprovedByFirstName VARCHAR(100),
    CreatedDate VARCHAR(50),
    Date VARCHAR(50),
    L2Id VARCHAR(50),
    L2Name VARCHAR(100),
    L3Id VARCHAR(50),
    L3Name VARCHAR(100),
    L4Id VARCHAR(50),
    L4Name VARCHAR(100),
    L5Id VARCHAR(50),
    L5Name VARCHAR(100),
    Problem VARCHAR(500),
    Status VARCHAR(50),
    UserName VARCHAR(50),
    UserFirstName VARCHAR(100)
);

CREATE TABLE dbo.Leaves (
    _id VARCHAR(50) NOT NULL PRIMARY KEY,
    UserName VARCHAR(50),
    UserFirstName VARCHAR(100),
    RoleName VARCHAR(100),
    L2Name VARCHAR(100),
    L3Name VARCHAR(100),
    L4Name VARCHAR(100),
    L5Name VARCHAR(100),
    FromDate VARCHAR(20),
    ToDate VARCHAR(20),
    LeavePurpose VARCHAR(100),
    ApprovedBy VARCHAR(50),
    ApprovedFirstName VARCHAR(100),
    LeaveStatus VARCHAR(10),
    CreatedDate VARCHAR(50),
    ApprovedDate VARCHAR(50),
    Remarks VARCHAR(500),
    ApprovalRemarks VARCHAR(500)
);

CREATE TABLE dbo.GeneralActivities (
    _id VARCHAR(50) NOT NULL PRIMARY KEY,
    Activity VARCHAR(50),
    ActivityValue VARCHAR(200),
    GeneralActivityValue VARCHAR(200),
    Brand VARCHAR(200),
    Crop VARCHAR(200),
    DateOfGeneralActivity VARCHAR(50),
    CreatedDate VARCHAR(50),
    Rating VARCHAR(50),
    L2Name VARCHAR(100),
    L3Name VARCHAR(100),
    L4Name VARCHAR(100),
    L5Name VARCHAR(100),
    GeneralActivityVillage VARCHAR(200),
    Address VARCHAR(500),
    GeneralActivityRemarks VARCHAR(1000),
    GeneralActivityFarmersCount VARCHAR(50),
    Expense VARCHAR(50),
    CreatedBy VARCHAR(50),
    Latitude VARCHAR(50),
    Longitude VARCHAR(50),
    GeneralActivityPhoto1 VARCHAR(1000),
    GeneralActivityPhoto2 VARCHAR(1000),
    GeneralActivityPhoto3 VARCHAR(1000),
    GeneralActivityPhoto4 VARCHAR(1000),
    GeneralActivityPhoto5 VARCHAR(1000),
    JsonData VARCHAR(10000)
);

CREATE TABLE dbo.UserDetails (
    _id VARCHAR(50) NOT NULL PRIMARY KEY,
    UserName VARCHAR(100),
    FirstName VARCHAR(200),
    LastName VARCHAR(200)
);
