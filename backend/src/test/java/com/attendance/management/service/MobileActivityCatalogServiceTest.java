package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MobileActivityCatalogServiceTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private RbacService rbacService;

    private MobileActivityCatalogService service;

    @BeforeEach
    void setUp() {
        service = new MobileActivityCatalogService(jdbc, rbacService);
    }

    @Test
    void displayNamesFollowTheReferenceLabels() {
        assertThat(ActivityCatalogNames.displayCategoryName("GO_FarmerEngagement"))
                .isEqualTo("Farmer Engagement");
        assertThat(ActivityCatalogNames.displayCategoryName("GO_RetailerEngagement"))
                .isEqualTo("Retailer Engagement");
        assertThat(ActivityCatalogNames.displayCategoryName("GO_GeneralAdvertising"))
                .isEqualTo("General Advertising");
        assertThat(ActivityCatalogNames.displayCategoryName("GO_Training/Review"))
                .isEqualTo("Training/Review");
    }

    @Test
    void categoryReadIsDeniedWithoutAddActivityFeature() {
        when(rbacService.effectivePermissions("ruser")).thenReturn(permissions(
                new RbacFeatureDto("F1", "FT0027", "ATTENDANCE", "Attendance",
                        "MO0001", "Mobile", true, true, false, "ROLE")));

        assertThatThrownBy(() -> service.categories("ruser", null))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Add Activity");
    }

    private static EffectivePermissionsDto permissions(RbacFeatureDto feature) {
        return new EffectivePermissionsDto(
                "U1", "ruser", "Ravi User", "RL000002", "Field Officer",
                "TE000001", "TENANT ONE", true, false,
                feature.granted() ? 1 : 0, 1, List.of(feature));
    }
}