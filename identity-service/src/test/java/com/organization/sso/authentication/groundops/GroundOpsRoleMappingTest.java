package com.organization.sso.authentication.groundops;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GroundOpsRoleMappingTest {

    @Test
    void mapsRoleNamesToStableRoleCodes() {
        assertThat(GroundOpsUserProvisioningService.mapRoleCode(
                "Field Officer", "GROUNDOPS_", "GROUNDOPS_EMPLOYEE"))
                .isEqualTo("GROUNDOPS_FIELD_OFFICER");
        assertThat(GroundOpsUserProvisioningService.mapRoleCode(
                "CORN PROJECT OFFICER", "GROUNDOPS_", "GROUNDOPS_EMPLOYEE"))
                .isEqualTo("GROUNDOPS_CORN_PROJECT_OFFICER");
        assertThat(GroundOpsUserProvisioningService.mapRoleCode(
                " ", "GROUNDOPS_", "GROUNDOPS_EMPLOYEE"))
                .isEqualTo("GROUNDOPS_EMPLOYEE");
        assertThat(GroundOpsUserProvisioningService.mapRoleCode(
                "GROUNDOPS_ADMIN", "GROUNDOPS_", "GROUNDOPS_EMPLOYEE"))
                .isEqualTo("GROUNDOPS_ADMIN");
    }

    @Test
    void treatsLegacyActiveValuesAsActive() {
        assertThat(JdbcGroundOpsIdentityProvider.isActive("1")).isTrue();
        assertThat(JdbcGroundOpsIdentityProvider.isActive("true")).isTrue();
        assertThat(JdbcGroundOpsIdentityProvider.isActive("YES")).isTrue();
        assertThat(JdbcGroundOpsIdentityProvider.isActive("0")).isFalse();
        assertThat(JdbcGroundOpsIdentityProvider.isActive("string")).isFalse();
        assertThat(JdbcGroundOpsIdentityProvider.isActive(null)).isFalse();
    }
}
