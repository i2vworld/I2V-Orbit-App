package com.attendance.management.controller;

import com.attendance.management.dto.MobileFarmerMeetingDto;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileFarmerMeetingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MobileFarmerMeetingController.class)
class MobileFarmerMeetingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MobileFarmerMeetingService service;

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
    void optionsUseAuthenticatedUser() throws Exception {
        when(service.options("ruser")).thenReturn(new MobileFarmerMeetingDto.Options(
                List.of(new MobileFarmerMeetingDto.FotOption(
                        "L400002", "BELLARY", "L1001", "INDIA", "L2001", "SOUTH UNIT 1",
                        "L30002", "BELLARY", "L400002", "BELLARY")),
                List.of(new MobileFarmerMeetingDto.BrandOption("BR0001", "Acerbo")),
                List.of(new MobileFarmerMeetingDto.CropOption("C0001", "CHILLI")),
                null));

        mockMvc.perform(get("/api/mobile/farmer-meetings/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fots.length()").value(1))
                .andExpect(jsonPath("$.fots[0].name").value("BELLARY"))
                .andExpect(jsonPath("$.brands[0].name").value("Acerbo"))
                .andExpect(jsonPath("$.crops[0].name").value("CHILLI"));
    }

    @Test
    void optionsExposeAssignmentMessageWhenNoFotIsMapped() throws Exception {
        when(service.options("ruser")).thenReturn(new MobileFarmerMeetingDto.Options(
                List.of(),
                List.of(new MobileFarmerMeetingDto.BrandOption("BR0001", "Acerbo")),
                List.of(new MobileFarmerMeetingDto.CropOption("C0001", "CHILLI")),
                "No FOT is assigned to your account. Contact your administrator."));

        mockMvc.perform(get("/api/mobile/farmer-meetings/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fots.length()").value(0))
                .andExpect(jsonPath("$.fotAssignmentMessage")
                        .value("No FOT is assigned to your account. Contact your administrator."));
    }

    @Test
    void submitAcceptsFiveMultipartPhotos() throws Exception {
        when(service.submit(eq("ruser"), eq("LKP0520"), eq("L400002"), eq("2026-12-14"),
                eq("BR0001"), eq("C0001"), isNull(), eq("Akluj-1"), eq("25"), eq("Remarks"),
                eq("FE1"), eq("[]"), any())).thenReturn(new MobileFarmerMeetingDto.SubmitResult(
                "A1", "Village games(Snake and Ladder etc) submitted successfully.", 5));

        var request = multipart("/api/mobile/farmer-meetings")
                .file(new MockMultipartFile("photos", "1.jpg", "image/jpeg", new byte[]{1}))
                .file(new MockMultipartFile("photos", "2.jpg", "image/jpeg", new byte[]{2}))
                .file(new MockMultipartFile("photos", "3.jpg", "image/jpeg", new byte[]{3}))
                .file(new MockMultipartFile("photos", "4.jpg", "image/jpeg", new byte[]{4}))
                .file(new MockMultipartFile("photos", "5.jpg", "image/jpeg", new byte[]{5}))
                .param("activityId", "LKP0520")
                .param("fotId", "L400002")
                .param("activityDate", "2026-12-14")
                .param("brandId", "BR0001")
                .param("cropId", "C0001")
                .param("locationVillage", "Akluj-1")
                .param("farmersCount", "25")
                .param("remarks", "Remarks")
                .param("clientRequestId", "FE1")
                .param("photoMetadata", "[]");

        mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photoCount").value(5))
                .andExpect(jsonPath("$.message")
                        .value("Village games(Snake and Ladder etc) submitted successfully."));
    }
}