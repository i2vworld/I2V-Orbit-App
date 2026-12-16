package com.attendance.management.controller;

import com.attendance.management.dto.MobileFarmerMeetingDto;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.service.MobileFarmerMeetingService;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Mobile Farmer Engagement activity form endpoints. The bearer-token principal
 * is the only accepted identity; feature, tenant, activity eligibility,
 * photo-count enforcement and capture-metadata validation live in the service.
 */
@RestController
@RequestMapping("/api/mobile/farmer-meetings")
@Validated
public class MobileFarmerMeetingController {

    private final MobileFarmerMeetingService service;

    public MobileFarmerMeetingController(MobileFarmerMeetingService service) {
        this.service = service;
    }

    @GetMapping("/options")
    public MobileFarmerMeetingDto.Options options() {
        return service.options(currentUsername());
    }

    @GetMapping("/villages")
    public List<MobileFarmerMeetingDto.VillageOption> villages(
            @RequestParam @Size(max = 40) String fotId,
            @RequestParam(required = false) @Size(max = 120) String search) {
        return service.villages(currentUsername(), fotId, search);
    }

    @PostMapping
    public MobileFarmerMeetingDto.SubmitResult submit(
            @RequestParam(required = false) @Size(max = 40) String activityId,
            @RequestParam(required = false) @Size(max = 40) String fotId,
            @RequestParam(required = false) @Size(max = 20) String activityDate,
            @RequestParam(required = false) @Size(max = 40) String brandId,
            @RequestParam(required = false) @Size(max = 40) String cropId,
            @RequestParam(required = false) @Size(max = 40) String villageId,
            @RequestParam(required = false) @Size(max = 200) String locationVillage,
            @RequestParam(required = false) @Size(max = 12) String farmersCount,
            @RequestParam(required = false) @Size(max = 2000) String remarks,
            @RequestParam(required = false) @Size(max = 100) String clientRequestId,
            @RequestParam(required = false) @Size(max = 30000) String photoMetadata,
            @RequestPart(value = "photos", required = false) MultipartFile[] photos) {
        return service.submit(
                currentUsername(), activityId, fotId, activityDate, brandId, cropId,
                villageId, locationVillage, farmersCount, remarks, clientRequestId,
                photoMetadata, photos);
    }

    @GetMapping("/{activityId}")
    public MobileFarmerMeetingDto.Detail detail(
            @PathVariable @Size(max = 40) String activityId) {
        return service.detail(currentUsername(), activityId);
    }

    @GetMapping("/photos/{fileName}")
    public ResponseEntity<Resource> photo(@PathVariable String fileName) {
        Resource resource = service.photo(currentUsername(), fileName);
        MediaType mediaType = MediaTypeFactory.getMediaType(fileName)
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok().contentType(mediaType).body(resource);
    }

    private static String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication == null ? null : authentication.getPrincipal();
        if (!(principal instanceof WorkspaceAccess access) || access.username() == null) {
            throw new InvalidCredentialsException();
        }
        return access.username();
    }
}