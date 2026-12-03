ALTER TABLE dbo.sso_applications
    ADD access_mode NVARCHAR(30) NOT NULL
        CONSTRAINT DF_sso_applications_access_mode DEFAULT 'SELECTED_EMPLOYEES';
GO

UPDATE dbo.sso_applications
SET access_mode = 'ADMIN_ONLY'
WHERE application_code = 'GROUNDOPS';
