-- GroundOps SSO is the shared employee sign-in entry point.
-- The Attendance and Admin modules enforce their own Admin-only access rules.
UPDATE dbo.sso_applications
SET access_mode = 'ALL_EMPLOYEES',
    updated_at = SYSUTCDATETIME(),
    version = version + 1
WHERE application_code = 'GROUNDOPS'
  AND access_mode <> 'ALL_EMPLOYEES';
