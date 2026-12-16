package com.attendance.management.repository;

import com.attendance.management.entity.GeneralActivity;
import com.attendance.management.repository.specification.ActivitySpecifications;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:activities-repo;DB_CLOSE_DELAY=-1;NON_KEYWORDS=DATE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:test-schema.sql"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class GeneralActivityRepositoryTest {

    @Autowired
    private GeneralActivityRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void insertActivities() {
        insert("1", "Farmer Engagement", "2026-09-29T04:11:35.157+0000",
                "WEST 1", "CHHINDWARA", "Seoni North", "1WZ064",
                "https://img.test/a1.jpg", "120.0", "3");
        insert("2", "Retailer Engagement", "2026-09-29T00:00:00.000+0000",
                "WEST 1", "CHHINDWARA", "Betul West", "1WZ337",
                "https://img.test/a2.jpg", "0.0", "");
        insert("3", "Training/Review", "2026-09-28T10:00:00.000+0000",
                "SOUTH UNIT 1", "BELLARY", "GULBERG", "I00899",
                "", "45.5", "12");
        insert("4", "Farmer Engagement", "2025-12-01T08:00:00.000+0000",
                "WEST 1", "PUNE", "Pune North", "1AZ901",
                "https://img.test/a4.jpg", "0.0", "0");
    }

    @Test
    void dateRangeFilterUsesIsoTextComparison() {
        List<GeneralActivity> day = repository.findAll(
                ActivitySpecifications.filtered(
                        LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 29),
                        null, null, null, null, null));
        assertThat(day).hasSize(2);

        List<GeneralActivity> week = repository.findAll(
                ActivitySpecifications.filtered(
                        LocalDate.of(2026, 9, 23), LocalDate.of(2026, 9, 29),
                        null, null, null, null, null));
        assertThat(week).hasSize(3);
    }

    @Test
    void hierarchyAndActivityTypeFiltersCombine() {
        List<GeneralActivity> squadRows = repository.findAll(
                ActivitySpecifications.filtered(
                        null, null, "west 1", "chhindwara", null, null, null));
        assertThat(squadRows).extracting(GeneralActivity::getId)
                .containsExactlyInAnyOrder("1", "2");

        List<GeneralActivity> typeRows = repository.findAll(
                ActivitySpecifications.filtered(
                        null, null, null, null, null, null,
                        List.of("training/review")));
        assertThat(typeRows).extracting(GeneralActivity::getId).containsExactly("3");
    }

    @Test
    void canonicalActivityTypeFilterMatchesSpacingVariants() {
        insert("5", "FarmerEngagement", "2026-09-29T05:00:00.000+0000",
                "WEST 1", "CHHINDWARA", "Seoni North", "1WZ064",
                "", "0.0", "2");

        List<GeneralActivity> rows = repository.findAll(
                ActivitySpecifications.filtered(
                        LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 29),
                        null, null, null, null, List.of("Farmer Engagement")));

        assertThat(rows).extracting(GeneralActivity::getActivityValue)
                .containsExactlyInAnyOrder("Farmer Engagement", "FarmerEngagement");
    }

    @Test
    void othersTypeFilterMatchesBlankStoredValues() {
        insert("6", "", "2026-09-29T06:00:00.000+0000",
                "WEST 1", "CHHINDWARA", "Seoni North", "1WZ064",
                "", "0.0", "1");

        List<GeneralActivity> rows = repository.findAll(
                ActivitySpecifications.filtered(
                        LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 29),
                        null, null, null, null, List.of("Others")));

        assertThat(rows).extracting(GeneralActivity::getId).containsExactly("6");
    }

    @Test
    void metaQueriesReturnLatestDateAndDistinctOptions() {
        assertThat(repository.findLatestActivityDate()).isEqualTo("2026-09-29");
        assertThat(repository.findDistinctActivityValues())
                .containsExactly("Farmer Engagement", "Retailer Engagement", "Training/Review");
        assertThat(repository.findDistinctBrands()).isEmpty();
    }

    @Test
    void summaryProjectionReturnsFilteredRows() {
        List<Object[]> rows = repository.findSummaryRows(
                ActivitySpecifications.filtered(
                        LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 29),
                        null, null, null, null, null));

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).hasSize(7);
        assertThat(rows)
                .anySatisfy(row -> assertThat(row[0]).isEqualTo("Farmer Engagement"));
        assertThat(rows)
                .anySatisfy(row -> assertThat(String.valueOf(row[6]))
                        .contains("\"GeneralActivityFarmersCount\":\"3\""));
    }

    private void insert(String id, String kind, String date, String unit, String squad,
                        String territory, String officer, String photo, String expense,
                        String growers) {
        String jsonData = """
                {"GeneralActivityValue":"%s","GeneralActivityFarmersCount":"%s",
                 "BrandValue":["Admire"],"CropValue":["CHILLI"]}
                """.formatted(kind, growers);
        jdbcTemplate.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, Activity, ActivityValue, DateOfGeneralActivity, L2Name, L3Name,
                 L4Name, CreatedBy, GeneralActivityPhoto1, Expense,
                 GeneralActivityFarmersCount, JsonData)
                VALUES (?, 'LC0043', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, kind, date, unit, squad, territory, officer, photo, expense,
                growers, jsonData);
    }
}
