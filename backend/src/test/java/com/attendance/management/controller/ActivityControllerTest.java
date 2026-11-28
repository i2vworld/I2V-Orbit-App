package com.attendance.management.controller;

import com.attendance.management.dto.ActivityDto;
import com.attendance.management.dto.ActivityMetaDto;
import com.attendance.management.dto.ActivitySummaryDto;
import com.attendance.management.dto.PageResponse;
import com.attendance.management.service.ActivityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ActivityController.class)
class ActivityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ActivityService activityService;

    @Test
    void activitiesReturnTheMappedPage() throws Exception {
        ActivityDto row = new ActivityDto(
                "act-1", "Farmer Engagement", "2026-09-29T04:11:35.157+0000",
                "WEST 1", "CHHINDWARA", "Seoni North", "Seoni North FOT 1", "Seoni",
                3, "field visit", "1WZ064", "Ritesh",
                List.of("https://example.test/photo-1.jpg"),
                "22.6036983", "79.5605467", "", 120.0,
                List.of("Aliette"), List.of("GARLIC"),
                "2026-09-29T04:11:35.157+0000", 3);
        PageResponse<ActivityDto> response = new PageResponse<>(
                List.of(row), 0, 100, 1, 1, true, true);

        when(activityService.getActivities(
                LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 29),
                null, null, null, null, null, 0, 100))
                .thenReturn(response);

        mockMvc.perform(get("/api/activities")
                        .param("startDate", "2026-09-29")
                        .param("endDate", "2026-09-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].kind").value("Farmer Engagement"))
                .andExpect(jsonPath("$.content[0].photos[0]")
                        .value("https://example.test/photo-1.jpg"))
                .andExpect(jsonPath("$.content[0].officerName").value("Ritesh"))
                .andExpect(jsonPath("$.content[0].rating").value(3))
                .andExpect(jsonPath("$.content[0].brands[0]").value("Aliette"))
                .andExpect(jsonPath("$.content[0].crops[0]").value("GARLIC"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void metaReturnsLatestDateAndOptions() throws Exception {
        when(activityService.meta())
                .thenReturn(new ActivityMetaDto(
                        "2026-09-29", 60929,
                        List.of("Farmer Engagement", "Retailer Engagement"),
                        List.of(), List.of()));

        mockMvc.perform(get("/api/activities/meta"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latestDate").value("2026-09-29"))
                .andExpect(jsonPath("$.totalRecords").value(60929))
                .andExpect(jsonPath("$.activityTypes[0]").value("Farmer Engagement"))
                .andExpect(jsonPath("$.brands").isEmpty())
                .andExpect(jsonPath("$.crops").isEmpty());
    }

    @Test
    void summaryReturnsKpisAndBuckets() throws Exception {
        when(activityService.summary(
                LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 29),
                null, null, null, null, null))
                .thenReturn(new ActivitySummaryDto(
                        new ActivitySummaryDto.Kpis(152, 0, 1450.0, 0, 0, 3),
                        List.of(new ActivitySummaryDto.Bucket("Farmer Engagement", 100, 0, 900.0)),
                        List.of(new ActivitySummaryDto.Bucket("Unbranded", 152, 0, 1450.0)),
                        List.of(new ActivitySummaryDto.Bucket("CHHINDWARA", 44, 0, 600.0)),
                        List.of(new ActivitySummaryDto.Bucket("2026-09", 152, 0, 1450.0))));

        mockMvc.perform(get("/api/activities/summary")
                        .param("startDate", "2026-09-01")
                        .param("endDate", "2026-09-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kpis.activities").value(152))
                .andExpect(jsonPath("$.kpis.brands").value(0))
                .andExpect(jsonPath("$.byKind[0].key").value("Farmer Engagement"))
                .andExpect(jsonPath("$.byBrand[0].key").value("Unbranded"))
                .andExpect(jsonPath("$.byMonth[0].key").value("2026-09"));
    }

    @Test
    void reversedDateRangeReturnsProblemDetail() throws Exception {
        when(activityService.getActivities(
                LocalDate.of(2026, 9, 29), LocalDate.of(2026, 9, 1),
                null, null, null, null, null, 0, 100))
                .thenThrow(new com.attendance.management.exception.InvalidFilterException(
                        "startDate must be on or before endDate."));

        mockMvc.perform(get("/api/activities")
                        .param("startDate", "2026-09-29")
                        .param("endDate", "2026-09-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"));
    }
}
