CREATE TABLE dbo.sso_users (
    id UNIQUEIDENTIFIER NOT NULL,
    username NVARCHAR(100) NOT NULL,
    email NVARCHAR(320) NULL,
    mobile_number NVARCHAR(20) NULL,
    first_name NVARCHAR(150) NULL,
    last_name NVARCHAR(150) NULL,
    display_name NVARCHAR(200) NULL,
    employee_code NVARCHAR(100) NULL,
    department NVARCHAR(150) NULL,
    designation NVARCHAR(150) NULL,
    status NVARCHAR(30) NOT NULL,
    account_locked BIT NOT NULL CONSTRAINT DF_sso_users_account_locked DEFAULT 0,
    email_verified BIT NOT NULL CONSTRAINT DF_sso_users_email_verified DEFAULT 0,
    mobile_verified BIT NOT NULL CONSTRAINT DF_sso_users_mobile_verified DEFAULT 0,
    mfa_enabled BIT NOT NULL CONSTRAINT DF_sso_users_mfa_enabled DEFAULT 0,
    password_reset_required BIT NOT NULL CONSTRAINT DF_sso_users_password_reset_required DEFAULT 1,
    last_login_at DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_users_version DEFAULT 0,
    CONSTRAINT PK_sso_users PRIMARY KEY (id),
    CONSTRAINT CK_sso_users_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED', 'SUSPENDED', 'PENDING_ACTIVATION'))
);

CREATE UNIQUE INDEX UX_sso_users_username ON dbo.sso_users (username);
CREATE UNIQUE INDEX UX_sso_users_email ON dbo.sso_users (email)
    WHERE email IS NOT NULL;
CREATE UNIQUE INDEX UX_sso_users_mobile ON dbo.sso_users (mobile_number)
    WHERE mobile_number IS NOT NULL;
CREATE UNIQUE INDEX UX_sso_users_employee_code ON dbo.sso_users (employee_code)
    WHERE employee_code IS NOT NULL;
CREATE INDEX IX_sso_users_status ON dbo.sso_users (status);
CREATE INDEX IX_sso_users_display_name ON dbo.sso_users (display_name);

CREATE TABLE dbo.sso_user_credentials (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    password_hash NVARCHAR(512) NULL,
    password_algorithm NVARCHAR(30) NULL,
    password_changed_at DATETIMEOFFSET(6) NULL,
    failed_login_attempts INT NOT NULL CONSTRAINT DF_sso_credentials_failed_attempts DEFAULT 0,
    last_failed_login_at DATETIMEOFFSET(6) NULL,
    locked_until DATETIMEOFFSET(6) NULL,
    must_change_password BIT NOT NULL CONSTRAINT DF_sso_credentials_must_change DEFAULT 1,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_credentials_version DEFAULT 0,
    CONSTRAINT PK_sso_user_credentials PRIMARY KEY (id),
    CONSTRAINT UQ_sso_credentials_user UNIQUE (user_id),
    CONSTRAINT FK_sso_credentials_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id)
);

CREATE INDEX IX_sso_credentials_locked_until ON dbo.sso_user_credentials (locked_until);

CREATE TABLE dbo.sso_applications (
    id UNIQUEIDENTIFIER NOT NULL,
    application_name NVARCHAR(200) NOT NULL,
    application_code NVARCHAR(100) NOT NULL,
    application_type NVARCHAR(30) NOT NULL,
    description NVARCHAR(1000) NULL,
    status NVARCHAR(20) NOT NULL,
    access_token_ttl_seconds INT NOT NULL CONSTRAINT DF_sso_app_access_ttl DEFAULT 900,
    refresh_token_ttl_seconds INT NOT NULL CONSTRAINT DF_sso_app_refresh_ttl DEFAULT 28800,
    id_token_ttl_seconds INT NOT NULL CONSTRAINT DF_sso_app_id_ttl DEFAULT 900,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_app_version DEFAULT 0,
    CONSTRAINT PK_sso_applications PRIMARY KEY (id),
    CONSTRAINT UQ_sso_applications_code UNIQUE (application_code),
    CONSTRAINT CK_sso_applications_type CHECK (application_type IN ('CONFIDENTIAL_CLIENT', 'PUBLIC_CLIENT')),
    CONSTRAINT CK_sso_applications_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX IX_sso_applications_status ON dbo.sso_applications (status);

CREATE TABLE dbo.sso_oauth_clients (
    id UNIQUEIDENTIFIER NOT NULL,
    application_id UNIQUEIDENTIFIER NOT NULL,
    client_id NVARCHAR(100) NOT NULL,
    client_name NVARCHAR(200) NOT NULL,
    require_pkce BIT NOT NULL CONSTRAINT DF_sso_clients_require_pkce DEFAULT 1,
    require_consent BIT NOT NULL CONSTRAINT DF_sso_clients_require_consent DEFAULT 0,
    backchannel_logout_uri NVARCHAR(2048) NULL,
    status NVARCHAR(20) NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_clients_version DEFAULT 0,
    CONSTRAINT PK_sso_oauth_clients PRIMARY KEY (id),
    CONSTRAINT UQ_sso_oauth_clients_client_id UNIQUE (client_id),
    CONSTRAINT FK_sso_oauth_clients_application FOREIGN KEY (application_id) REFERENCES dbo.sso_applications (id),
    CONSTRAINT CK_sso_oauth_clients_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX IX_sso_oauth_clients_application ON dbo.sso_oauth_clients (application_id);

CREATE TABLE dbo.sso_client_redirect_uris (
    id UNIQUEIDENTIFIER NOT NULL,
    oauth_client_id UNIQUEIDENTIFIER NOT NULL,
    uri NVARCHAR(2048) NOT NULL,
    uri_hash VARCHAR(64) NOT NULL,
    uri_type NVARCHAR(20) NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_sso_client_redirect_uris PRIMARY KEY (id),
    CONSTRAINT UQ_sso_client_redirect UNIQUE (oauth_client_id, uri_type, uri_hash),
    CONSTRAINT FK_sso_client_redirect_client FOREIGN KEY (oauth_client_id) REFERENCES dbo.sso_oauth_clients (id) ON DELETE CASCADE,
    CONSTRAINT CK_sso_client_redirect_type CHECK (uri_type IN ('REDIRECT', 'POST_LOGOUT'))
);

CREATE INDEX IX_sso_client_redirect_client ON dbo.sso_client_redirect_uris (oauth_client_id);

CREATE TABLE dbo.sso_roles (
    id UNIQUEIDENTIFIER NOT NULL,
    role_code NVARCHAR(100) NOT NULL,
    role_name NVARCHAR(150) NOT NULL,
    description NVARCHAR(500) NULL,
    role_type NVARCHAR(20) NOT NULL,
    application_id UNIQUEIDENTIFIER NULL,
    system_role BIT NOT NULL CONSTRAINT DF_sso_roles_system DEFAULT 0,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_roles_version DEFAULT 0,
    CONSTRAINT PK_sso_roles PRIMARY KEY (id),
    CONSTRAINT UQ_sso_roles_code UNIQUE (role_code),
    CONSTRAINT FK_sso_roles_application FOREIGN KEY (application_id) REFERENCES dbo.sso_applications (id),
    CONSTRAINT CK_sso_roles_type CHECK (role_type IN ('GLOBAL', 'APPLICATION'))
);

CREATE INDEX IX_sso_roles_application ON dbo.sso_roles (application_id);

CREATE TABLE dbo.sso_permissions (
    id UNIQUEIDENTIFIER NOT NULL,
    permission_code NVARCHAR(150) NOT NULL,
    permission_name NVARCHAR(200) NOT NULL,
    description NVARCHAR(500) NULL,
    application_id UNIQUEIDENTIFIER NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_permissions_version DEFAULT 0,
    CONSTRAINT PK_sso_permissions PRIMARY KEY (id),
    CONSTRAINT UQ_sso_permissions_code UNIQUE (permission_code),
    CONSTRAINT FK_sso_permissions_application FOREIGN KEY (application_id) REFERENCES dbo.sso_applications (id)
);

CREATE INDEX IX_sso_permissions_application ON dbo.sso_permissions (application_id);

CREATE TABLE dbo.sso_role_permissions (
    role_id UNIQUEIDENTIFIER NOT NULL,
    permission_id UNIQUEIDENTIFIER NOT NULL,
    CONSTRAINT PK_sso_role_permissions PRIMARY KEY (role_id, permission_id),
    CONSTRAINT FK_sso_role_permissions_role FOREIGN KEY (role_id) REFERENCES dbo.sso_roles (id) ON DELETE CASCADE,
    CONSTRAINT FK_sso_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES dbo.sso_permissions (id) ON DELETE CASCADE
);

CREATE TABLE dbo.sso_user_roles (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    role_id UNIQUEIDENTIFIER NOT NULL,
    application_id UNIQUEIDENTIFIER NULL,
    assigned_at DATETIMEOFFSET(6) NOT NULL,
    assigned_by UNIQUEIDENTIFIER NULL,
    CONSTRAINT PK_sso_user_roles PRIMARY KEY (id),
    CONSTRAINT UQ_sso_user_roles UNIQUE (user_id, role_id),
    CONSTRAINT FK_sso_user_roles_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id) ON DELETE CASCADE,
    CONSTRAINT FK_sso_user_roles_role FOREIGN KEY (role_id) REFERENCES dbo.sso_roles (id) ON DELETE CASCADE,
    CONSTRAINT FK_sso_user_roles_application FOREIGN KEY (application_id) REFERENCES dbo.sso_applications (id)
);

CREATE INDEX IX_sso_user_roles_user ON dbo.sso_user_roles (user_id);
CREATE INDEX IX_sso_user_roles_role ON dbo.sso_user_roles (role_id);

CREATE TABLE dbo.sso_user_application_access (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    application_id UNIQUEIDENTIFIER NOT NULL,
    status NVARCHAR(20) NOT NULL,
    granted_at DATETIMEOFFSET(6) NOT NULL,
    granted_by UNIQUEIDENTIFIER NULL,
    revoked_at DATETIMEOFFSET(6) NULL,
    CONSTRAINT PK_sso_user_application_access PRIMARY KEY (id),
    CONSTRAINT UQ_sso_user_application UNIQUE (user_id, application_id),
    CONSTRAINT FK_sso_user_app_access_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id) ON DELETE CASCADE,
    CONSTRAINT FK_sso_user_app_access_application FOREIGN KEY (application_id) REFERENCES dbo.sso_applications (id),
    CONSTRAINT CK_sso_user_app_access_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX IX_sso_user_app_access_application ON dbo.sso_user_application_access (application_id);

CREATE TABLE dbo.sso_sessions (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    spring_session_id NVARCHAR(200) NOT NULL,
    user_agent NVARCHAR(500) NULL,
    ip_hash VARCHAR(64) NULL,
    ip_masked NVARCHAR(64) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    last_accessed_at DATETIMEOFFSET(6) NOT NULL,
    idle_expires_at DATETIMEOFFSET(6) NOT NULL,
    expires_at DATETIMEOFFSET(6) NOT NULL,
    revoked_at DATETIMEOFFSET(6) NULL,
    revoked_reason NVARCHAR(100) NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_sessions_version DEFAULT 0,
    CONSTRAINT PK_sso_sessions PRIMARY KEY (id),
    CONSTRAINT UQ_sso_sessions_spring_id UNIQUE (spring_session_id),
    CONSTRAINT FK_sso_sessions_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id)
);

CREATE INDEX IX_sso_sessions_user ON dbo.sso_sessions (user_id);
CREATE INDEX IX_sso_sessions_expires ON dbo.sso_sessions (expires_at);
CREATE INDEX IX_sso_sessions_active ON dbo.sso_sessions (revoked_at, expires_at);

CREATE TABLE dbo.sso_refresh_tokens (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    session_id UNIQUEIDENTIFIER NULL,
    authorization_id NVARCHAR(100) NOT NULL,
    client_id NVARCHAR(100) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    token_family_id UNIQUEIDENTIFIER NOT NULL,
    parent_token_hash VARCHAR(64) NULL,
    status NVARCHAR(20) NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    issued_at DATETIMEOFFSET(6) NOT NULL,
    expires_at DATETIMEOFFSET(6) NOT NULL,
    rotated_at DATETIMEOFFSET(6) NULL,
    revoked_at DATETIMEOFFSET(6) NULL,
    revoked_reason NVARCHAR(100) NULL,
    reuse_detected BIT NOT NULL CONSTRAINT DF_sso_refresh_reuse DEFAULT 0,
    version BIGINT NOT NULL CONSTRAINT DF_sso_refresh_version DEFAULT 0,
    CONSTRAINT PK_sso_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT UQ_sso_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT FK_sso_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id),
    CONSTRAINT FK_sso_refresh_tokens_session FOREIGN KEY (session_id) REFERENCES dbo.sso_sessions (id),
    CONSTRAINT CK_sso_refresh_status CHECK (status IN ('ACTIVE', 'ROTATED', 'REVOKED', 'EXPIRED'))
);

CREATE INDEX IX_sso_refresh_user ON dbo.sso_refresh_tokens (user_id);
CREATE INDEX IX_sso_refresh_session ON dbo.sso_refresh_tokens (session_id);
CREATE INDEX IX_sso_refresh_family ON dbo.sso_refresh_tokens (token_family_id);
CREATE INDEX IX_sso_refresh_auth ON dbo.sso_refresh_tokens (authorization_id);

CREATE TABLE dbo.sso_login_history (
    id BIGINT IDENTITY(1,1) NOT NULL,
    user_id UNIQUEIDENTIFIER NULL,
    username_attempted NVARCHAR(100) NULL,
    event_type NVARCHAR(40) NOT NULL,
    application_id UNIQUEIDENTIFIER NULL,
    ip_hash VARCHAR(64) NULL,
    ip_masked NVARCHAR(64) NULL,
    user_agent NVARCHAR(500) NULL,
    failure_reason NVARCHAR(100) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_sso_login_history PRIMARY KEY (id)
);

CREATE INDEX IX_sso_login_history_user ON dbo.sso_login_history (user_id, created_at DESC);
CREATE INDEX IX_sso_login_history_created ON dbo.sso_login_history (created_at DESC);

CREATE TABLE dbo.sso_audit_logs (
    id BIGINT IDENTITY(1,1) NOT NULL,
    actor_user_id UNIQUEIDENTIFIER NULL,
    actor_username NVARCHAR(100) NULL,
    action NVARCHAR(100) NOT NULL,
    entity_type NVARCHAR(50) NULL,
    entity_id NVARCHAR(100) NULL,
    application_id UNIQUEIDENTIFIER NULL,
    outcome NVARCHAR(20) NOT NULL,
    details NVARCHAR(MAX) NULL,
    ip_hash VARCHAR(64) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_sso_audit_logs PRIMARY KEY (id)
);

CREATE INDEX IX_sso_audit_logs_created ON dbo.sso_audit_logs (created_at DESC);
CREATE INDEX IX_sso_audit_logs_actor ON dbo.sso_audit_logs (actor_user_id, created_at DESC);
CREATE INDEX IX_sso_audit_logs_entity ON dbo.sso_audit_logs (entity_type, entity_id);
CREATE INDEX IX_sso_audit_logs_application ON dbo.sso_audit_logs (application_id, created_at DESC);

CREATE TABLE dbo.sso_password_history (
    id BIGINT IDENTITY(1,1) NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    password_hash NVARCHAR(512) NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_sso_password_history PRIMARY KEY (id),
    CONSTRAINT FK_sso_password_history_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id) ON DELETE CASCADE
);

CREATE INDEX IX_sso_password_history_user ON dbo.sso_password_history (user_id, created_at DESC);

CREATE TABLE dbo.sso_password_reset_tokens (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIMEOFFSET(6) NOT NULL,
    used_at DATETIMEOFFSET(6) NULL,
    requested_ip_hash VARCHAR(64) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_sso_password_reset_tokens PRIMARY KEY (id),
    CONSTRAINT UQ_sso_password_reset_hash UNIQUE (token_hash),
    CONSTRAINT FK_sso_password_reset_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id) ON DELETE CASCADE
);

CREATE INDEX IX_sso_password_reset_user ON dbo.sso_password_reset_tokens (user_id);

CREATE TABLE dbo.sso_mfa_settings (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    mfa_enabled BIT NOT NULL CONSTRAINT DF_sso_mfa_enabled DEFAULT 0,
    mfa_type NVARCHAR(20) NOT NULL CONSTRAINT DF_sso_mfa_type DEFAULT 'TOTP',
    totp_secret_encrypted NVARCHAR(1024) NULL,
    secret_created_at DATETIMEOFFSET(6) NULL,
    confirmed_at DATETIMEOFFSET(6) NULL,
    failed_attempts INT NOT NULL CONSTRAINT DF_sso_mfa_failed DEFAULT 0,
    locked_until DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_mfa_version DEFAULT 0,
    CONSTRAINT PK_sso_mfa_settings PRIMARY KEY (id),
    CONSTRAINT UQ_sso_mfa_settings_user UNIQUE (user_id),
    CONSTRAINT FK_sso_mfa_settings_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id) ON DELETE CASCADE
);

CREATE TABLE dbo.sso_mfa_recovery_codes (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    used_at DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_sso_mfa_recovery_codes PRIMARY KEY (id),
    CONSTRAINT UQ_sso_mfa_recovery_code UNIQUE (user_id, code_hash),
    CONSTRAINT FK_sso_mfa_recovery_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id) ON DELETE CASCADE
);

CREATE INDEX IX_sso_mfa_recovery_user ON dbo.sso_mfa_recovery_codes (user_id);

CREATE TABLE dbo.sso_external_identity_mapping (
    id UNIQUEIDENTIFIER NOT NULL,
    user_id UNIQUEIDENTIFIER NOT NULL,
    provider NVARCHAR(50) NOT NULL,
    external_user_id NVARCHAR(200) NOT NULL,
    external_username NVARCHAR(200) NULL,
    external_employee_code NVARCHAR(100) NULL,
    source_system NVARCHAR(100) NULL,
    password_reset_required BIT NOT NULL CONSTRAINT DF_sso_external_reset DEFAULT 1,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_sso_external_identity_mapping PRIMARY KEY (id),
    CONSTRAINT UQ_sso_external_provider_id UNIQUE (provider, external_user_id),
    CONSTRAINT UQ_sso_external_user_provider UNIQUE (user_id, provider),
    CONSTRAINT FK_sso_external_user FOREIGN KEY (user_id) REFERENCES dbo.sso_users (id) ON DELETE CASCADE
);

CREATE TABLE dbo.sso_signing_key_metadata (
    id UNIQUEIDENTIFIER NOT NULL,
    key_id NVARCHAR(100) NOT NULL,
    key_type NVARCHAR(20) NOT NULL,
    algorithm NVARCHAR(20) NOT NULL,
    public_key_pem NVARCHAR(MAX) NOT NULL,
    encrypted_private_key NVARCHAR(MAX) NOT NULL,
    status NVARCHAR(20) NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    activated_at DATETIMEOFFSET(6) NULL,
    retired_at DATETIMEOFFSET(6) NULL,
    expires_at DATETIMEOFFSET(6) NULL,
    version BIGINT NOT NULL CONSTRAINT DF_sso_signing_version DEFAULT 0,
    CONSTRAINT PK_sso_signing_key_metadata PRIMARY KEY (id),
    CONSTRAINT UQ_sso_signing_key_id UNIQUE (key_id),
    CONSTRAINT CK_sso_signing_status CHECK (status IN ('ACTIVE', 'RETIRED', 'REVOKED'))
);

CREATE INDEX IX_sso_signing_status ON dbo.sso_signing_key_metadata (status);

CREATE TABLE dbo.sso_security_policies (
    id UNIQUEIDENTIFIER NOT NULL,
    policy_key NVARCHAR(100) NOT NULL,
    policy_value NVARCHAR(2000) NOT NULL,
    description NVARCHAR(500) NULL,
    updated_at DATETIMEOFFSET(6) NOT NULL,
    updated_by UNIQUEIDENTIFIER NULL,
    CONSTRAINT PK_sso_security_policies PRIMARY KEY (id),
    CONSTRAINT UQ_sso_security_policies_key UNIQUE (policy_key)
);

CREATE TABLE dbo.sso_migration_runs (
    id UNIQUEIDENTIFIER NOT NULL,
    source_system NVARCHAR(100) NOT NULL,
    started_at DATETIMEOFFSET(6) NOT NULL,
    completed_at DATETIMEOFFSET(6) NULL,
    status NVARCHAR(30) NOT NULL,
    total_records INT NOT NULL CONSTRAINT DF_sso_migration_total DEFAULT 0,
    migrated INT NOT NULL CONSTRAINT DF_sso_migration_migrated DEFAULT 0,
    duplicates INT NOT NULL CONSTRAINT DF_sso_migration_duplicates DEFAULT 0,
    inactive INT NOT NULL CONSTRAINT DF_sso_migration_inactive DEFAULT 0,
    failed INT NOT NULL CONSTRAINT DF_sso_migration_failed DEFAULT 0,
    password_reset_required INT NOT NULL CONSTRAINT DF_sso_migration_reset DEFAULT 0,
    details NVARCHAR(MAX) NULL,
    triggered_by UNIQUEIDENTIFIER NULL,
    CONSTRAINT PK_sso_migration_runs PRIMARY KEY (id)
);

CREATE INDEX IX_sso_migration_runs_started ON dbo.sso_migration_runs (started_at DESC);

CREATE TABLE dbo.oauth2_registered_client (
    id VARCHAR(100) NOT NULL,
    client_id VARCHAR(100) NOT NULL,
    client_id_issued_at DATETIME2(6) NOT NULL CONSTRAINT DF_oauth2_client_issued DEFAULT SYSUTCDATETIME(),
    client_secret VARCHAR(500) NULL,
    client_secret_expires_at DATETIME2(6) NULL,
    client_name VARCHAR(200) NOT NULL,
    client_authentication_methods VARCHAR(1000) NOT NULL,
    authorization_grant_types VARCHAR(1000) NOT NULL,
    redirect_uris VARCHAR(1000) NULL,
    post_logout_redirect_uris VARCHAR(1000) NULL,
    scopes VARCHAR(1000) NOT NULL,
    client_settings VARCHAR(2000) NOT NULL,
    token_settings VARCHAR(2000) NOT NULL,
    CONSTRAINT PK_oauth2_registered_client PRIMARY KEY (id)
);

CREATE UNIQUE INDEX UX_oauth2_registered_client_client_id ON dbo.oauth2_registered_client (client_id);

CREATE TABLE dbo.oauth2_authorization (
    id VARCHAR(100) NOT NULL,
    registered_client_id VARCHAR(100) NOT NULL,
    principal_name VARCHAR(200) NOT NULL,
    authorization_grant_type VARCHAR(100) NOT NULL,
    authorized_scopes VARCHAR(1000) NULL,
    attributes VARBINARY(MAX) NULL,
    state VARCHAR(500) NULL,
    authorization_code_value VARBINARY(MAX) NULL,
    authorization_code_issued_at DATETIME2(6) NULL,
    authorization_code_expires_at DATETIME2(6) NULL,
    authorization_code_metadata VARBINARY(MAX) NULL,
    access_token_value VARBINARY(MAX) NULL,
    access_token_issued_at DATETIME2(6) NULL,
    access_token_expires_at DATETIME2(6) NULL,
    access_token_metadata VARBINARY(MAX) NULL,
    access_token_type VARCHAR(100) NULL,
    access_token_scopes VARCHAR(1000) NULL,
    oidc_id_token_value VARBINARY(MAX) NULL,
    oidc_id_token_issued_at DATETIME2(6) NULL,
    oidc_id_token_expires_at DATETIME2(6) NULL,
    oidc_id_token_metadata VARBINARY(MAX) NULL,
    refresh_token_value VARBINARY(MAX) NULL,
    refresh_token_issued_at DATETIME2(6) NULL,
    refresh_token_expires_at DATETIME2(6) NULL,
    refresh_token_metadata VARBINARY(MAX) NULL,
    user_code_value VARBINARY(MAX) NULL,
    user_code_issued_at DATETIME2(6) NULL,
    user_code_expires_at DATETIME2(6) NULL,
    user_code_metadata VARBINARY(MAX) NULL,
    device_code_value VARBINARY(MAX) NULL,
    device_code_issued_at DATETIME2(6) NULL,
    device_code_expires_at DATETIME2(6) NULL,
    device_code_metadata VARBINARY(MAX) NULL,
    CONSTRAINT PK_oauth2_authorization PRIMARY KEY (id)
);

CREATE INDEX IX_oauth2_authorization_principal ON dbo.oauth2_authorization (principal_name);
CREATE INDEX IX_oauth2_authorization_client ON dbo.oauth2_authorization (registered_client_id);

CREATE TABLE dbo.oauth2_authorization_consent (
    registered_client_id VARCHAR(100) NOT NULL,
    principal_name VARCHAR(200) NOT NULL,
    authorities VARCHAR(1000) NOT NULL,
    CONSTRAINT PK_oauth2_authorization_consent PRIMARY KEY (registered_client_id, principal_name)
);
