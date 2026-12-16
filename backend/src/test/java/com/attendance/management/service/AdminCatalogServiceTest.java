package com.attendance.management.service;

import com.attendance.management.dto.AdminUserDto;
import com.attendance.management.dto.CatalogRowDto;
import com.attendance.management.entity.GeoFot;
import com.attendance.management.entity.GeoUnit;
import com.attendance.management.entity.UserDetails;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.repository.AppRoleRepository;
import com.attendance.management.repository.BrandRepository;
import com.attendance.management.repository.GeoFotRepository;
import com.attendance.management.repository.GeoSquadRepository;
import com.attendance.management.repository.GeoTerritoryRepository;
import com.attendance.management.repository.GeoUnitRepository;
import com.attendance.management.repository.LookupCategoryRepository;
import com.attendance.management.repository.LookupItemRepository;
import com.attendance.management.repository.UserDetailsRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminCatalogServiceTest {

    private final BrandRepository brandRepository = mock(BrandRepository.class);
    private final GeoUnitRepository geoUnitRepository = mock(GeoUnitRepository.class);
    private final GeoSquadRepository geoSquadRepository = mock(GeoSquadRepository.class);
    private final GeoTerritoryRepository geoTerritoryRepository = mock(GeoTerritoryRepository.class);
    private final GeoFotRepository geoFotRepository = mock(GeoFotRepository.class);
    private final UserDetailsRepository userDetailsRepository = mock(UserDetailsRepository.class);

    private AdminCatalogService service() {
        return new AdminCatalogService(
                brandRepository,
                mock(LookupCategoryRepository.class),
                mock(LookupItemRepository.class),
                geoUnitRepository,
                geoSquadRepository,
                geoTerritoryRepository,
                geoFotRepository,
                userDetailsRepository,
                mock(AppRoleRepository.class),
                mock(com.attendance.management.repository.AppModuleRepository.class),
                mock(com.attendance.management.repository.FeatureRepository.class));
    }

    @Test
    void multilingualJsonIsParsedToEnglishText() {
        assertThat(AdminCatalogService.parseMultilingual("{\"en\":\"Acerbo\"}"))
                .isEqualTo("Acerbo");
        assertThat(AdminCatalogService.parseMultilingual("SupplierType"))
                .isEqualTo("SupplierType");
        assertThat(AdminCatalogService.parseMultilingual("  Adora  ")).isEqualTo("Adora");
    }

    @Test
    void blankOrUnusableValuesReturnNull() {
        assertThat(AdminCatalogService.parseMultilingual(null)).isNull();
        assertThat(AdminCatalogService.parseMultilingual("   ")).isNull();
        assertThat(AdminCatalogService.parseMultilingual("{\"fr\":\"Seul\"}")).isNull();
        assertThat(AdminCatalogService.parseMultilingual("{not json")).isNull();
    }

    @Test
    void activeFlagUnderstandsStoredTextValues() {
        assertThat(AdminCatalogService.parseActive("1")).isTrue();
        assertThat(AdminCatalogService.parseActive("true")).isTrue();
        assertThat(AdminCatalogService.parseActive("0")).isFalse();
        assertThat(AdminCatalogService.parseActive(null)).isFalse();
        assertThat(AdminCatalogService.parseActive("yes")).isFalse();
    }

    @Test
    void activeProductCategoriesAreParsedDeduplicatedAndSorted() {
        when(brandRepository.findActiveProductCategoryNames()).thenReturn(List.of(
                "{\"en\":\"SEED TREATMENT\",\"fr\":\"SEED TREATMENT\"}",
                "INSECTICIDES",
                "{\"en\":\"INSECTICIDES\"}",
                "  HERBICIDES  "));

        assertThat(service().productCategories())
                .containsExactly("HERBICIDES", "INSECTICIDES", "SEED TREATMENT");
    }

    @Test
    void geoUnitsAreMappedAndSortedByName() {
        GeoUnit west = mock(GeoUnit.class);
        when(west.getId()).thenReturn("L2002");
        when(west.getCountry()).thenReturn("INDIA");
        when(west.getName()).thenReturn("WEST 1");
        when(west.getCode()).thenReturn("WT1");
        when(west.getActive()).thenReturn("1");

        GeoUnit south = mock(GeoUnit.class);
        when(south.getId()).thenReturn("L2001");
        when(south.getCountry()).thenReturn("INDIA");
        when(south.getName()).thenReturn("SOUTH UNIT 1");
        when(south.getCode()).thenReturn("SU1");
        when(south.getActive()).thenReturn("0");

        when(geoUnitRepository.findAll()).thenReturn(List.of(west, south));

        List<CatalogRowDto> rows = service().geo("units");

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).name()).isEqualTo("SOUTH UNIT 1");
        assertThat(rows.get(0).parent()).isEqualTo("INDIA");
        assertThat(rows.get(0).code()).isEqualTo("SU1");
        assertThat(rows.get(0).active()).isFalse();
        assertThat(rows.get(1).name()).isEqualTo("WEST 1");
        assertThat(rows.get(1).active()).isTrue();
    }

    @Test
    void geoFotsExposeTheFullHierarchy() {
        GeoFot fot = mock(GeoFot.class);
        when(fot.getId()).thenReturn("fot-1");
        when(fot.getCountry()).thenReturn("INDIA");
        when(fot.getUnit()).thenReturn("SOUTH UNIT 1");
        when(fot.getSquad()).thenReturn("BELLARY");
        when(fot.getParentName()).thenReturn("BELLARY");
        when(fot.getName()).thenReturn("Bellary");
        when(fot.getCode()).thenReturn("L50003");
        when(fot.getActive()).thenReturn("1");
        when(geoFotRepository.findAll()).thenReturn(List.of(fot));

        List<CatalogRowDto> rows = service().geo("fots");

        assertThat(rows).hasSize(1);
        CatalogRowDto row = rows.get(0);
        assertThat(row.country()).isEqualTo("INDIA");
        assertThat(row.unit()).isEqualTo("SOUTH UNIT 1");
        assertThat(row.squad()).isEqualTo("BELLARY");
        assertThat(row.parent()).isEqualTo("BELLARY");
        assertThat(row.name()).isEqualTo("Bellary");
        assertThat(row.code()).isEqualTo("L50003");
        assertThat(row.active()).isTrue();
    }

    @Test
    void unknownGeoLevelIsRejected() {
        assertThatThrownBy(() -> service().geo("countries"))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("units, squads, territories or fots");
    }

    @Test
    void missingGeoLevelIsRejected() {
        assertThatThrownBy(() -> service().geo("  "))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("geo level is required");
    }

    @Test
    void istDatesAreFormattedAndSentinelsBecomeNull() {
        assertThat(AdminCatalogService.formatIstDate("2025-07-31T18:30:00.000+0000"))
                .isEqualTo("01-08-2025");
        assertThat(AdminCatalogService.formatIstDate("2026-07-30T18:30:00.000+0000"))
                .isEqualTo("31-07-2026");
        assertThat(AdminCatalogService.formatIstDate("0001-01-01T00:00:00.000+0000"))
                .isNull();
        assertThat(AdminCatalogService.formatIstDate("  ")).isNull();
        assertThat(AdminCatalogService.formatIstDate(null)).isNull();
    }

    @Test
    void adminUsersExposeEveryRealColumn() {
        UserDetails row = mock(UserDetails.class);
        when(row.getId()).thenReturn("u1");
        when(row.getUserName()).thenReturn("I00606");
        when(row.getFirstName()).thenReturn("Basavaraj");
        when(row.getLastName()).thenReturn("I");
        when(row.getMobile()).thenReturn("9902751756");
        when(row.getRoleName()).thenReturn("Field Officer");
        when(row.getVersionNo()).thenReturn("2.0.8");
        when(row.getDateOfJoining()).thenReturn("2025-07-31T18:30:00.000+0000");
        when(row.getDateOfResignOrBreak()).thenReturn("0001-01-01T00:00:00.000+0000");
        when(row.getGreytHR()).thenReturn("606");
        when(row.getActive()).thenReturn("1");
        when(row.getUnitName()).thenReturn("WEST 1");
        when(row.getSquadName()).thenReturn("SOLAPUR");
        when(row.getPassword()).thenReturn("Test@1");
        when(userDetailsRepository.findAll()).thenReturn(List.of(row));

        List<AdminUserDto> rows = service().adminUsers();

        assertThat(rows).hasSize(1);
        AdminUserDto dto = rows.get(0);
        assertThat(dto.userName()).isEqualTo("I00606");
        assertThat(dto.firstName()).isEqualTo("Basavaraj");
        assertThat(dto.lastName()).isEqualTo("I");
        assertThat(dto.mobile()).isEqualTo("9902751756");
        assertThat(dto.role()).isEqualTo("Field Officer");
        assertThat(dto.version()).isEqualTo("2.0.8");
        assertThat(dto.doj()).isEqualTo("01-08-2025");
        assertThat(dto.resignDate()).isNull();
        assertThat(dto.greytHR()).isEqualTo("606");
        assertThat(dto.active()).isTrue();
        assertThat(dto.unitName()).isEqualTo("WEST 1");
        assertThat(dto.squadName()).isEqualTo("SOLAPUR");
        assertThat(dto.password()).isEqualTo("Test@1");
    }
}
