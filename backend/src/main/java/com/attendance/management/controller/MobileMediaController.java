package com.attendance.management.controller;

import com.attendance.management.service.MobileMediaStorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public read-only media routes for mobile-uploaded activity photos and
 * expense bill proofs. The unguessable stored filenames allow image tags to
 * load them without an Authorization header, matching the mobile backend.
 */
@RestController
public class MobileMediaController {

    private final MobileMediaStorageService mediaStorage;

    public MobileMediaController(MobileMediaStorageService mediaStorage) {
        this.mediaStorage = mediaStorage;
    }

    @GetMapping("/api/mobile/farmer-meetings/photos/{fileName}")
    public ResponseEntity<Resource> farmerMeetingPhoto(@PathVariable String fileName) {
        return mediaResponse(mediaStorage.loadFarmerMeetingPhoto(fileName));
    }

    @GetMapping("/api/mobile/workspace/expenses/proofs/{fileName}")
    public ResponseEntity<Resource> expenseProof(@PathVariable String fileName) {
        return mediaResponse(mediaStorage.loadExpenseProof(fileName));
    }

    private static ResponseEntity<Resource> mediaResponse(Resource resource) {
        MediaType mediaType = MediaTypeFactory.getMediaType(resource.getFilename())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(mediaType)
                // Mobile uploads can be reprocessed in place after a color fix,
                // so never let browsers keep serving a stale cached image.
                .cacheControl(CacheControl.noStore())
                .body(resource);
    }
}
