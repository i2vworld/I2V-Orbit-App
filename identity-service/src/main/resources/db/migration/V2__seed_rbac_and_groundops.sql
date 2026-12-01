DECLARE @groundops UNIQUEIDENTIFIER = '11111111-1111-1111-1111-111111111111';
DECLARE @now DATETIME2(6) = SYSUTCDATETIME();

IF NOT EXISTS (SELECT 1 FROM dbo.sso_applications WHERE application_code = 'GROUNDOPS')
BEGIN
    INSERT INTO dbo.sso_applications
        (id, application_name, application_code, application_type, description, status,
         access_token_ttl_seconds, refresh_token_ttl_seconds, id_token_ttl_seconds,
         created_at, updated_at, version)
    VALUES
        (@groundops, 'GroundOps', 'GROUNDOPS', 'CONFIDENTIAL_CLIENT',
         'GroundOps field operations application (existing employee system).',
         'ACTIVE', 900, 28800, 900, @now, @now, 0);
END

DECLARE @roles TABLE (role_code NVARCHAR(100), role_name NVARCHAR(150), description NVARCHAR(500), role_type NVARCHAR(20), application_id UNIQUEIDENTIFIER);
INSERT INTO @roles (role_code, role_name, description, role_type, application_id) VALUES
    ('SUPER_ADMIN', 'Super Administrator', 'Full control of the identity platform.', 'GLOBAL', NULL),
    ('ORGANIZATION_ADMIN', 'Organization Administrator', 'Manages users, applications, roles and security policies.', 'GLOBAL', NULL),
    ('APPLICATION_ADMIN', 'Application Administrator', 'Manages application access and application roles.', 'GLOBAL', NULL),
    ('MANAGER', 'Manager', 'Managerial access to application data.', 'GLOBAL', NULL),
    ('EMPLOYEE', 'Employee', 'Standard employee identity.', 'GLOBAL', NULL),
    ('GROUNDOPS_EMPLOYEE', 'GroundOps Employee', 'GroundOps employee role.', 'APPLICATION', @groundops),
    ('GROUNDOPS_ADMIN', 'GroundOps Administrator', 'GroundOps administrator role.', 'APPLICATION', @groundops),
    ('GROUNDOPS_GEO_MANAGER', 'GroundOps Geography Manager', 'GroundOps geography manager role.', 'APPLICATION', @groundops);

INSERT INTO dbo.sso_roles (id, role_code, role_name, description, role_type, application_id, system_role, created_at, updated_at, version)
SELECT NEWID(), r.role_code, r.role_name, r.description, r.role_type, r.application_id, 1, @now, @now, 0
FROM @roles r
WHERE NOT EXISTS (SELECT 1 FROM dbo.sso_roles existing WHERE existing.role_code = r.role_code);

DECLARE @permissions TABLE (permission_code NVARCHAR(150), permission_name NVARCHAR(200), description NVARCHAR(500), application_id UNIQUEIDENTIFIER);
INSERT INTO @permissions (permission_code, permission_name, description, application_id) VALUES
    ('SSO_USER_VIEW', 'View users', 'View the central user directory.', NULL),
    ('SSO_USER_CREATE', 'Create users', 'Create central user identities.', NULL),
    ('SSO_USER_UPDATE', 'Update users', 'Update user profile and account information.', NULL),
    ('SSO_USER_DEACTIVATE', 'Deactivate users', 'Activate, deactivate, lock and unlock accounts.', NULL),
    ('SSO_USER_RESET_PASSWORD', 'Reset user password', 'Issue a one-time password for a user.', NULL),
    ('SSO_APPLICATION_VIEW', 'View applications', 'View registered applications and clients.', NULL),
    ('SSO_APPLICATION_CREATE', 'Create applications', 'Register new OAuth applications.', NULL),
    ('SSO_APPLICATION_UPDATE', 'Update applications', 'Update application and client configuration.', NULL),
    ('SSO_APPLICATION_ROTATE_SECRET', 'Rotate client secret', 'Rotate confidential client secrets.', NULL),
    ('SSO_ROLE_VIEW', 'View roles', 'View roles and permissions.', NULL),
    ('SSO_ROLE_CREATE', 'Create roles', 'Create custom roles.', NULL),
    ('SSO_ROLE_UPDATE', 'Update roles', 'Update roles and role permissions.', NULL),
    ('SSO_ROLE_ASSIGN', 'Assign roles', 'Assign roles to users.', NULL),
    ('SSO_SESSION_VIEW', 'View sessions', 'View active SSO sessions for any user.', NULL),
    ('SSO_SESSION_REVOKE', 'Revoke sessions', 'Force logout and revoke sessions.', NULL),
    ('SSO_AUDIT_VIEW', 'View audit logs', 'View authentication and administration audit records.', NULL),
    ('SSO_POLICY_VIEW', 'View security policies', 'View authentication policy configuration.', NULL),
    ('SSO_POLICY_UPDATE', 'Update security policies', 'Change authentication policy configuration.', NULL),
    ('SSO_MIGRATION_RUN', 'Run identity migration', 'Run the GroundOps employee migration.', NULL),
    ('SSO_SIGNING_KEY_VIEW', 'View signing keys', 'View signing key metadata without key material.', NULL),
    ('SSO_SIGNING_KEY_ROTATE', 'Rotate signing keys', 'Create and retire JWT signing keys.', NULL),
    ('GROUNDOPS_USER_VIEW', 'GroundOps user view', 'View GroundOps employee records.', @groundops),
    ('GROUNDOPS_USER_CREATE', 'GroundOps user create', 'Create GroundOps employee records.', @groundops),
    ('GROUNDOPS_REPORT_VIEW', 'GroundOps report view', 'View GroundOps reports.', @groundops),
    ('CAMPAIGN_CREATE', 'Campaign create', 'Create campaign records.', NULL),
    ('CAMPAIGN_APPROVE', 'Campaign approve', 'Approve campaign records.', NULL),
    ('HR_EMPLOYEE_VIEW', 'HR employee view', 'View employee records in the HR system.', NULL);

INSERT INTO dbo.sso_permissions (id, permission_code, permission_name, description, application_id, created_at, updated_at)
SELECT NEWID(), p.permission_code, p.permission_name, p.description, p.application_id, @now, @now
FROM @permissions p
WHERE NOT EXISTS (SELECT 1 FROM dbo.sso_permissions existing WHERE existing.permission_code = p.permission_code);

INSERT INTO dbo.sso_role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM dbo.sso_roles r
CROSS JOIN dbo.sso_permissions p
WHERE r.role_code = 'SUPER_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM dbo.sso_role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

INSERT INTO dbo.sso_role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM dbo.sso_roles r
JOIN dbo.sso_permissions p ON p.permission_code LIKE 'SSO_%'
WHERE r.role_code = 'ORGANIZATION_ADMIN'
  AND p.permission_code <> 'SSO_SIGNING_KEY_ROTATE'
  AND NOT EXISTS (SELECT 1 FROM dbo.sso_role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

INSERT INTO dbo.sso_role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM dbo.sso_roles r
JOIN dbo.sso_permissions p ON p.permission_code IN
    ('SSO_APPLICATION_VIEW', 'SSO_USER_VIEW', 'SSO_ROLE_VIEW', 'SSO_ROLE_ASSIGN',
     'SSO_SESSION_VIEW', 'SSO_SESSION_REVOKE', 'SSO_AUDIT_VIEW')
WHERE r.role_code = 'APPLICATION_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM dbo.sso_role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

INSERT INTO dbo.sso_role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM dbo.sso_roles r
JOIN dbo.sso_permissions p ON p.permission_code IN ('GROUNDOPS_USER_VIEW', 'GROUNDOPS_USER_CREATE', 'GROUNDOPS_REPORT_VIEW')
WHERE r.role_code = 'GROUNDOPS_ADMIN'
  AND NOT EXISTS (SELECT 1 FROM dbo.sso_role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

INSERT INTO dbo.sso_role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM dbo.sso_roles r
JOIN dbo.sso_permissions p ON p.permission_code IN ('GROUNDOPS_USER_VIEW', 'GROUNDOPS_REPORT_VIEW')
WHERE r.role_code = 'GROUNDOPS_GEO_MANAGER'
  AND NOT EXISTS (SELECT 1 FROM dbo.sso_role_permissions rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);

INSERT INTO dbo.sso_security_policies (id, policy_key, policy_value, description, updated_at)
SELECT NEWID(), v.policy_key, v.policy_value, v.description, @now
FROM (VALUES
    ('password.min_length', '12', 'Minimum password length.'),
    ('password.history_count', '5', 'Number of previous passwords rejected.'),
    ('password.max_failed_attempts', '5', 'Failed logins before temporary lockout.'),
    ('password.lockout_duration_minutes', '15', 'Temporary lockout duration in minutes.'),
    ('session.idle_timeout_minutes', '30', 'Idle timeout for browser SSO sessions.'),
    ('session.absolute_timeout_minutes', '720', 'Absolute lifetime for browser SSO sessions.'),
    ('mfa.required_for_privileged', 'true', 'Require MFA for privileged administrators.')
) v(policy_key, policy_value, description)
WHERE NOT EXISTS (SELECT 1 FROM dbo.sso_security_policies existing WHERE existing.policy_key = v.policy_key);
