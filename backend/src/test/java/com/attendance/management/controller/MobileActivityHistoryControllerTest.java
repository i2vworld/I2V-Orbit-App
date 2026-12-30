package com.attendance.management.controller;

import com.attendance.management.dto.MobileActivityHistoryDto;
import com.attendance.management.exception.ResourceNotFoundException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileActivityHistoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileActivityHistoryController.class)
class MobileActivityHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileActivityHistoryService service;

    @BeforeEach
    void authenticate() {
        WorkspaceAccess access = WorkspaceAccess.employee("ruser");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "token", List.of()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void activitiesListUsesAuthenticatedUserSearchAndLimit() throws Exception {
        when(service.activities("ruser", "ravi", 20)).thenReturn(
                new MobileActivityHistoryDto.ActivityHistoryPage(List.of(new MobileActivityHistoryDto.ActivityHistoryRow(
                        "A1", "loc-1", "Farmer Engagement", "Farmer field visit",
                        "Ravi", "9876543210", "COTTON", "Confidor Super", "Ieeja",
                        12, "good", "Completed", "2026-07-31", "2026-07-31T02:52:20.330+0000",
                        true, true))));

        mockMvc.perform(get("/api/mobile/workspace/activities")
                        .param("search", "ravi")
                        .param("limit", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("A1"))
                .andExpect(jsonPath("$.content[0].localId").value("loc-1"))
                .andExpect(jsonPath("$.content[0].categoryName").value("Farmer Engagement"))
                .andExpect(jsonPath("$.content[0].activityName").value("Farmer field visit"))
                .andExpect(jsonPath("$.content[0].farmerName").value("Ravi"))
                .andExpect(jsonPath("$.content[0].farmerMobile").value("9876543210"))
                .andExpect(jsonPath("$.content[0].crop").value("COTTON"))
                .andExpect(jsonPath("$.content[0].brand").value("Confidor Super"))
                .andExpect(jsonPath("$.content[0].village").value("Ieeja"))
                .andExpect(jsonPath("$.content[0].farmersCount").value(12))
                .andExpect(jsonPath("$.content[0].remarks").value("good"))
                .andExpect(jsonPath("$.content[0].status").value("Completed"))
                .andExpect(jsonPath("$.content[0].activityDate").value("2026-07-31"))
                .andExpect(jsonPath("$.content[0].createdAt").value("2026-07-31T02:52:20.330+0000"))
                .andExpect(jsonPath("$.content[0].hasPhotos").value(true))
                .andExpect(jsonPath("$.content[0].expenseLinked").value(true));

        verify(service).activities("ruser", "ravi", 20);
    }

    @Test
    void activitiesDefaultToLimit50() throws Exception {
        when(service.activities("ruser", null, 50)).thenReturn(
                new MobileActivityHistoryDto.ActivityHistoryPage(List.of()));

        mockMvc.perform(get("/api/mobile/workspace/activities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        verify(service).activities("ruser", null, 50);
    }

    @Test
    void activityDetailUsesAuthenticatedUserAndId() throws Exception {
        when(service.activity("ruser", "A1")).thenReturn(new MobileActivityHistoryDto.ActivityHistoryRow(
                "A1", "loc-1", "Farmer Engagement", "Farmer field visit",
                null, null, null, null, "BOATH", null, "Nativo", "Completed",
                "2026-03-06", "2026-03-06T10:00:00.000+0000", true, false));

        mockMvc.perform(get("/api/mobile/workspace/activities/A1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("A1"))
                .andExpect(jsonPath("$.farmersCount").value(nullValue()))
                .andExpect(jsonPath("$.hasPhotos").value(true))
                .andExpect(jsonPath("$.expenseLinked").value(false));
    }

    @Test
    void missingActivityReturnsProblemDetail() throws Exception {
        when(service.activity("ruser", "NOPE"))
                .thenThrow(new ResourceNotFoundException("Activity not found."));

        mockMvc.perform(get("/api/mobile/workspace/activities/NOPE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not found"))
                .andExpect(jsonPath("$.detail").value("Activity not found."));
    }
}
