package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileWorkspaceDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidFilterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MobileWorkspaceServiceTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private RbacService rbacService;

    private MobileWorkspaceService service;

    @BeforeEach
    void setUp() {
        service = new MobileWorkspaceService(jdbc, rbacService);
    }

    @Test
    void demoReadIsDeniedWhenFeatureIsNotGranted() {
        when(rbacService.effectivePermissions("ruser")).thenReturn(permissions(
                new RbacFeatureDto("F1", "FT0027", "ATTENDANCE", "Attendance",
                        "MO0001", "Mobile", true, true, false, "ROLE")));

        assertThatThrownBy(() -> service.demos("ruser", "CP", null))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("not enabled");
    }

    @Test
    void demoWriteIsDeniedForReadOnlyGrant() {
        when(rbacService.effectivePermissions("ruser")).thenReturn(permissions(
                new RbacFeatureDto("F2", "FT0029", "CPDEMO", "CP demo",
                        "MO0001", "Mobile", true, true, true, "ROLE")));

        MobileWorkspaceDto.DemoCreateRequest request =
                new MobileWorkspaceDto.DemoCreateRequest(
                        "CP", "Farmer", "9999999999", "Paddy", "Brand",
                        "1", "2026-12-14", "");

        assertThatThrownBy(() -> service.createDemo("ruser", request))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("read-only");
    }

    @Test
    void demoSourceMustBeCpOrSeed() {
        assertThatThrownBy(() -> service.demos("ruser", "OTHER", null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("CP or SEED");
    }

    private static EffectivePermissionsDto permissions(RbacFeatureDto feature) {
        return new EffectivePermissionsDto(
                "U1", "ruser", "Ravi User", "RL000002", "Field Officer",
                "TE000001", "TENANT ONE", true, false,
                feature.granted() ? 1 : 0, 1, List.of(feature));
    }
}