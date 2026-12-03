package com.organization.sso.users;

import com.organization.sso.common.persistence.AbstractMutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "sso_users")
public class SsoUser extends AbstractMutableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "username", nullable = false, length = 100)
    private String username;

    @Column(name = "email", length = 320)
    private String email;

    @Column(name = "mobile_number", length = 20)
    private String mobileNumber;

    @Column(name = "first_name", length = 150)
    private String firstName;

    @Column(name = "last_name", length = 150)
    private String lastName;

    @Column(name = "display_name", length = 200)
    private String displayName;

    @Column(name = "employee_code", length = 100)
    private String employeeCode;

    @Column(name = "department", length = 150)
    private String department;

    @Column(name = "designation", length = 150)
    private String designation;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private AccountStatus status = AccountStatus.PENDING_ACTIVATION;

    @Column(name = "account_locked", nullable = false)
    private boolean accountLocked;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "mobile_verified", nullable = false)
    private boolean mobileVerified;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled;

    @Column(name = "password_reset_required", nullable = false)
    private boolean passwordResetRequired = true;

    @Column(name = "l1_id", length = 100)
    private String l1Id;

    @Column(name = "l1_name", length = 150)
    private String l1Name;

    @Column(name = "l2_id", length = 100)
    private String l2Id;

    @Column(name = "l2_name", length = 150)
    private String l2Name;

    @Column(name = "l3_id", length = 100)
    private String l3Id;

    @Column(name = "l3_name", length = 150)
    private String l3Name;

    @Column(name = "l4_id", length = 100)
    private String l4Id;

    @Column(name = "l4_name", length = 150)
    private String l4Name;

    @Column(name = "l5_id", length = 100)
    private String l5Id;

    @Column(name = "l5_name", length = 150)
    private String l5Name;

    @Column(name = "groundops_role_id", length = 100)
    private String groundopsRoleId;

    @Column(name = "tenant_id", length = 100)
    private String tenantId;

    @Column(name = "tenant_name", length = 150)
    private String tenantName;
    @Column(name = "last_login_at")
    private OffsetDateTime lastLoginAt;

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public void setMobileNumber(String mobileNumber) {
        this.mobileNumber = mobileNumber;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getEmployeeCode() {
        return employeeCode;
    }

    public void setEmployeeCode(String employeeCode) {
        this.employeeCode = employeeCode;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getDesignation() {
        return designation;
    }

    public void setDesignation(String designation) {
        this.designation = designation;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public void setStatus(AccountStatus status) {
        this.status = status;
    }

    public boolean isAccountLocked() {
        return accountLocked;
    }

    public void setAccountLocked(boolean accountLocked) {
        this.accountLocked = accountLocked;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public boolean isMobileVerified() {
        return mobileVerified;
    }

    public void setMobileVerified(boolean mobileVerified) {
        this.mobileVerified = mobileVerified;
    }

    public boolean isMfaEnabled() {
        return mfaEnabled;
    }

    public void setMfaEnabled(boolean mfaEnabled) {
        this.mfaEnabled = mfaEnabled;
    }

    public boolean isPasswordResetRequired() {
        return passwordResetRequired;
    }

    public void setPasswordResetRequired(boolean passwordResetRequired) {
        this.passwordResetRequired = passwordResetRequired;
    }

    public String getL1Id() {
        return l1Id;
    }

    public void setL1Id(String l1Id) {
        this.l1Id = l1Id;
    }

    public String getL1Name() {
        return l1Name;
    }

    public void setL1Name(String l1Name) {
        this.l1Name = l1Name;
    }

    public String getL2Id() {
        return l2Id;
    }

    public void setL2Id(String l2Id) {
        this.l2Id = l2Id;
    }

    public String getL2Name() {
        return l2Name;
    }

    public void setL2Name(String l2Name) {
        this.l2Name = l2Name;
    }

    public String getL3Id() {
        return l3Id;
    }

    public void setL3Id(String l3Id) {
        this.l3Id = l3Id;
    }

    public String getL3Name() {
        return l3Name;
    }

    public void setL3Name(String l3Name) {
        this.l3Name = l3Name;
    }

    public String getL4Id() {
        return l4Id;
    }

    public void setL4Id(String l4Id) {
        this.l4Id = l4Id;
    }

    public String getL4Name() {
        return l4Name;
    }

    public void setL4Name(String l4Name) {
        this.l4Name = l4Name;
    }

    public String getL5Id() {
        return l5Id;
    }

    public void setL5Id(String l5Id) {
        this.l5Id = l5Id;
    }

    public String getL5Name() {
        return l5Name;
    }

    public void setL5Name(String l5Name) {
        this.l5Name = l5Name;
    }

    public String getGroundopsRoleId() {
        return groundopsRoleId;
    }

    public void setGroundopsRoleId(String groundopsRoleId) {
        this.groundopsRoleId = groundopsRoleId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getTenantName() {
        return tenantName;
    }

    public void setTenantName(String tenantName) {
        this.tenantName = tenantName;
    }
    public OffsetDateTime getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(OffsetDateTime lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }
}
