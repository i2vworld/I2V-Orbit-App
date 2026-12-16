package com.attendance.management.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FarmerEngagementActivitiesTest {

    @Test
    void supportsTheTenEligibleFarmerEngagementActivities() {
        for (int number = 518; number <= 527; number++) {
            assertThat(FarmerEngagementActivities.isSupported(String.format("LKP%04d", number))).isTrue();
        }
        assertThat(FarmerEngagementActivities.isSupported(" lkp0520 ")).isTrue();
        assertThat(FarmerEngagementActivities.resolve("")).isEqualTo("LKP0518");
        assertThat(FarmerEngagementActivities.resolve("lkp0527")).isEqualTo("LKP0527");
    }

    @Test
    void excludesProductDemonstrationAndOthers() {
        assertThat(FarmerEngagementActivities.isSupported("LKP0528")).isFalse();
        assertThat(FarmerEngagementActivities.isSupported("LKP0529")).isFalse();
        assertThat(FarmerEngagementActivities.isSupported("LKP0517")).isFalse();
        assertThat(FarmerEngagementActivities.isSupported(null)).isFalse();
    }
}
