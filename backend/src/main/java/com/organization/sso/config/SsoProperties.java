package com.organization.sso.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public class SsoProperties {

    private String issuer = "http://localhost:9000";
    private String displayName = "Organization Identity";
    private final Security security = new Security();
    private final Cors cors = new Cors();
    private final Bootstrap bootstrap = new Bootstrap();
    private final GroundOps groundops = new GroundOps();
    private final Mail mail = new Mail();

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public Security getSecurity() {
        return security;
    }

    public Cors getCors() {
        return cors;
    }

    public Bootstrap getBootstrap() {
        return bootstrap;
    }

    public GroundOps getGroundops() {
        return groundops;
    }

    public Mail getMail() {
        return mail;
    }

    public static class Security {

        private final Session session = new Session();
        private final Password password = new Password();
        private final Mfa mfa = new Mfa();
        private final Signing signing = new Signing();
        private final Secrets secrets = new Secrets();
        private final RateLimit rateLimit = new RateLimit();
        private List<String> formActionOrigins = new ArrayList<>();

        public Session getSession() {
            return session;
        }

        public List<String> getFormActionOrigins() {
            return formActionOrigins;
        }

        public void setFormActionOrigins(List<String> formActionOrigins) {
            this.formActionOrigins = formActionOrigins == null ? new ArrayList<>() : formActionOrigins;
        }

        public Password getPassword() {
            return password;
        }

        public Mfa getMfa() {
            return mfa;
        }

        public Signing getSigning() {
            return signing;
        }

        public Secrets getSecrets() {
            return secrets;
        }

        public RateLimit getRateLimit() {
            return rateLimit;
        }
    }

    public static class Session {

        private Duration idleTimeout = Duration.ofMinutes(30);
        private Duration absoluteTimeout = Duration.ofHours(12);
        private Duration touchInterval = Duration.ofSeconds(30);

        public Duration getIdleTimeout() {
            return idleTimeout;
        }

        public void setIdleTimeout(Duration idleTimeout) {
            this.idleTimeout = idleTimeout;
        }

        public Duration getAbsoluteTimeout() {
            return absoluteTimeout;
        }

        public void setAbsoluteTimeout(Duration absoluteTimeout) {
            this.absoluteTimeout = absoluteTimeout;
        }

        public Duration getTouchInterval() {
            return touchInterval;
        }

        public void setTouchInterval(Duration touchInterval) {
            this.touchInterval = touchInterval;
        }
    }

    public static class Password {

        private int minLength = 12;
        private int maxLength = 128;
        private boolean requireUppercase = true;
        private boolean requireLowercase = true;
        private boolean requireDigit = true;
        private boolean requireSpecial = true;
        private int historyCount = 5;
        private int expirationDays = 0;
        private Duration resetTokenTtl = Duration.ofMinutes(30);
        private int maxFailedAttempts = 5;
        private Duration lockoutDuration = Duration.ofMinutes(15);

        public int getMinLength() {
            return minLength;
        }

        public void setMinLength(int minLength) {
            this.minLength = minLength;
        }

        public int getMaxLength() {
            return maxLength;
        }

        public void setMaxLength(int maxLength) {
            this.maxLength = maxLength;
        }

        public boolean isRequireUppercase() {
            return requireUppercase;
        }

        public void setRequireUppercase(boolean requireUppercase) {
            this.requireUppercase = requireUppercase;
        }

        public boolean isRequireLowercase() {
            return requireLowercase;
        }

        public void setRequireLowercase(boolean requireLowercase) {
            this.requireLowercase = requireLowercase;
        }

        public boolean isRequireDigit() {
            return requireDigit;
        }

        public void setRequireDigit(boolean requireDigit) {
            this.requireDigit = requireDigit;
        }

        public boolean isRequireSpecial() {
            return requireSpecial;
        }

        public void setRequireSpecial(boolean requireSpecial) {
            this.requireSpecial = requireSpecial;
        }

        public int getHistoryCount() {
            return historyCount;
        }

        public void setHistoryCount(int historyCount) {
            this.historyCount = historyCount;
        }

        public int getExpirationDays() {
            return expirationDays;
        }

        public void setExpirationDays(int expirationDays) {
            this.expirationDays = expirationDays;
        }

        public Duration getResetTokenTtl() {
            return resetTokenTtl;
        }

        public void setResetTokenTtl(Duration resetTokenTtl) {
            this.resetTokenTtl = resetTokenTtl;
        }

        public int getMaxFailedAttempts() {
            return maxFailedAttempts;
        }

        public void setMaxFailedAttempts(int maxFailedAttempts) {
            this.maxFailedAttempts = maxFailedAttempts;
        }

        public Duration getLockoutDuration() {
            return lockoutDuration;
        }

        public void setLockoutDuration(Duration lockoutDuration) {
            this.lockoutDuration = lockoutDuration;
        }
    }

    public static class Mfa {

        private String issuer = "Organization Identity";
        private boolean requiredForPrivileged = true;
        private int recoveryCodeCount = 10;
        private int timeStepSeconds = 30;
        private int window = 1;

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public boolean isRequiredForPrivileged() {
            return requiredForPrivileged;
        }

        public void setRequiredForPrivileged(boolean requiredForPrivileged) {
            this.requiredForPrivileged = requiredForPrivileged;
        }

        public int getRecoveryCodeCount() {
            return recoveryCodeCount;
        }

        public void setRecoveryCodeCount(int recoveryCodeCount) {
            this.recoveryCodeCount = recoveryCodeCount;
        }

        public int getTimeStepSeconds() {
            return timeStepSeconds;
        }

        public void setTimeStepSeconds(int timeStepSeconds) {
            this.timeStepSeconds = timeStepSeconds;
        }

        public int getWindow() {
            return window;
        }

        public void setWindow(int window) {
            this.window = window;
        }
    }

    public static class Signing {

        private String algorithm = "RS256";
        private int rsaKeySize = 2048;
        private int retentionDays = 90;
        private int autoRotateDays = 0;

        public String getAlgorithm() {
            return algorithm;
        }

        public void setAlgorithm(String algorithm) {
            this.algorithm = algorithm;
        }

        public int getRsaKeySize() {
            return rsaKeySize;
        }

        public void setRsaKeySize(int rsaKeySize) {
            this.rsaKeySize = rsaKeySize;
        }

        public int getRetentionDays() {
            return retentionDays;
        }

        public void setRetentionDays(int retentionDays) {
            this.retentionDays = retentionDays;
        }

        public int getAutoRotateDays() {
            return autoRotateDays;
        }

        public void setAutoRotateDays(int autoRotateDays) {
            this.autoRotateDays = autoRotateDays;
        }
    }

    public static class Secrets {

        private String masterKey = "";
        private String localKeyFile = "data/.sso-master-key";

        public String getMasterKey() {
            return masterKey;
        }

        public void setMasterKey(String masterKey) {
            this.masterKey = masterKey;
        }

        public String getLocalKeyFile() {
            return localKeyFile;
        }

        public void setLocalKeyFile(String localKeyFile) {
            this.localKeyFile = localKeyFile;
        }
    }

    public static class RateLimit {

        private boolean enabled = true;
        private int maxAttempts = 20;
        private Duration window = Duration.ofMinutes(5);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public Duration getWindow() {
            return window;
        }

        public void setWindow(Duration window) {
            this.window = window;
        }
    }

    public static class Cors {

        private List<String> allowedOrigins = new ArrayList<>(List.of(
                "http://localhost:5173", "http://localhost:3000", "http://localhost:4173"));
        private List<String> allowedMethods = new ArrayList<>(List.of(
                "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }

        public List<String> getAllowedMethods() {
            return allowedMethods;
        }

        public void setAllowedMethods(List<String> allowedMethods) {
            this.allowedMethods = allowedMethods;
        }
    }

    public static class Bootstrap {

        private final Admin admin = new Admin();
        private final GroundOpsClient groundopsClient = new GroundOpsClient();

        public Admin getAdmin() {
            return admin;
        }

        public GroundOpsClient getGroundopsClient() {
            return groundopsClient;
        }
    }

    public static class Admin {

        private boolean enabled = true;
        private String username = "";
        private String password = "";
        private String email = "";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }
    }

    public static class GroundOpsClient {

        private boolean enabled = false;
        private String clientId = "groundops";
        private String clientSecret = "";
        private List<String> redirectUris = new ArrayList<>();
        private List<String> postLogoutRedirectUris = new ArrayList<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getClientId() {
            return clientId;
        }

        public void setClientId(String clientId) {
            this.clientId = clientId;
        }

        public String getClientSecret() {
            return clientSecret;
        }

        public void setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
        }

        public List<String> getRedirectUris() {
            return redirectUris;
        }

        public void setRedirectUris(List<String> redirectUris) {
            this.redirectUris = redirectUris;
        }

        public List<String> getPostLogoutRedirectUris() {
            return postLogoutRedirectUris;
        }

        public void setPostLogoutRedirectUris(List<String> postLogoutRedirectUris) {
            this.postLogoutRedirectUris = postLogoutRedirectUris;
        }
    }

    public static class GroundOps {

        private boolean enabled = false;
        private String url = "";
        private String username = "";
        private String password = "";
        private String employeeTable = "dbo.UserDetails";
        private boolean geoFallbackEnabled = false;
        private String rolePrefix = "GROUNDOPS_";
        private String defaultRole = "GROUNDOPS_EMPLOYEE";
        private int batchSize = 100;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getEmployeeTable() {
            return employeeTable;
        }

        public void setEmployeeTable(String employeeTable) {
            this.employeeTable = employeeTable;
        }

        public boolean isGeoFallbackEnabled() {
            return geoFallbackEnabled;
        }

        public void setGeoFallbackEnabled(boolean geoFallbackEnabled) {
            this.geoFallbackEnabled = geoFallbackEnabled;
        }

        public String getRolePrefix() {
            return rolePrefix;
        }

        public void setRolePrefix(String rolePrefix) {
            this.rolePrefix = rolePrefix;
        }

        public String getDefaultRole() {
            return defaultRole;
        }

        public void setDefaultRole(String defaultRole) {
            this.defaultRole = defaultRole;
        }

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }
    }

    public static class Mail {

        private String from = "no-reply@i2vworld.com";
        private String passwordResetSubject = "Reset your organization password";

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }

        public String getPasswordResetSubject() {
            return passwordResetSubject;
        }

        public void setPasswordResetSubject(String passwordResetSubject) {
            this.passwordResetSubject = passwordResetSubject;
        }
    }
}
