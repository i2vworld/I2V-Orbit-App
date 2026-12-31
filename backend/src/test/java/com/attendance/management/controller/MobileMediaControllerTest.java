package com.attendance.management.controller;

import com.attendance.management.service.MobileMediaStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MobileMediaControllerTest {

    @TempDir
    Path tempDir;

    @Test
    void servesSharedActivityPhotosAndExpenseProofsWithoutAuthentication() throws Exception {
        Path farmerDir = tempDir.resolve("farmer-meetings");
        Path proofDir = tempDir.resolve("expense-proofs");
        Files.createDirectories(farmerDir);
        Files.createDirectories(proofDir);
        byte[] photoBytes = {1, 2, 3, 4};
        byte[] proofBytes = {5, 6, 7, 8};
        Files.write(farmerDir.resolve("activity.jpg"), photoBytes);
        Files.write(proofDir.resolve("bill.jpeg"), proofBytes);

        MobileMediaStorageService storage =
                new MobileMediaStorageService(farmerDir.toString(), proofDir.toString());
        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new MobileMediaController(storage))
                .build();

        mockMvc.perform(get("/api/mobile/farmer-meetings/photos/activity.jpg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(photoBytes))
                .andExpect(header().string("Cache-Control", containsString("no-store")));

        mockMvc.perform(get("/api/mobile/workspace/expenses/proofs/bill.jpeg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(proofBytes));

        mockMvc.perform(get("/api/mobile/workspace/expenses/proofs/missing.jpeg"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsUnsafeOrMissingMediaNames() {
        MobileMediaStorageService storage = new MobileMediaStorageService(
                tempDir.resolve("farmer-meetings").toString(),
                tempDir.resolve("expense-proofs").toString());

        assertThatThrownBy(() -> storage.loadFarmerMeetingPhoto("../secret.jpg"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThatThrownBy(() -> storage.loadExpenseProof("missing.jpeg"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }
}
