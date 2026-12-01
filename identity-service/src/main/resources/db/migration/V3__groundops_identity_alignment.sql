IF EXISTS (SELECT 1 FROM sys.indexes
           WHERE name = 'UX_sso_users_mobile' AND object_id = OBJECT_ID('dbo.sso_users'))
BEGIN
    DROP INDEX UX_sso_users_mobile ON dbo.sso_users;
END;

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'IX_sso_users_mobile' AND object_id = OBJECT_ID('dbo.sso_users'))
BEGIN
    CREATE INDEX IX_sso_users_mobile ON dbo.sso_users (mobile_number);
END;

IF EXISTS (SELECT 1 FROM sys.indexes
           WHERE name = 'UX_sso_users_employee_code' AND object_id = OBJECT_ID('dbo.sso_users'))
BEGIN
    DROP INDEX UX_sso_users_employee_code ON dbo.sso_users;
END;

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'IX_sso_users_employee_code' AND object_id = OBJECT_ID('dbo.sso_users'))
BEGIN
    CREATE INDEX IX_sso_users_employee_code ON dbo.sso_users (employee_code);
END;
