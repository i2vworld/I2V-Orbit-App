package com.attendance.management.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Read-only access to mobile-uploaded media stored on the shared local disk.
 * The mobile backend writes these files using unguessable stored filenames;
 * this service resolves them for the Orbit web frontend without exposing paths.
 */
@Service
public class MobileMediaStorageService {

    private static final String SAFE_NAME = "[A-Za-z0-9][A-Za-z0-9._-]*";

    private final Path farmerMeetingRoot;
    private final Path expenseProofRoot;

    public MobileMediaStorageService(
            @Value("${app.farmer-meeting.upload-dir:uploads/farmer-meetings}")
            String farmerMeetingDir,
            @Value("${app.expense-proof.upload-dir:uploads/expense-proofs}")
            String expenseProofDir) {
        this.farmerMeetingRoot = Paths.get(farmerMeetingDir).toAbsolutePath().normalize();
        this.expenseProofRoot = Paths.get(expenseProofDir).toAbsolutePath().normalize();
    }

    public Resource loadFarmerMeetingPhoto(String fileName) {
        return load(farmerMeetingRoot, fileName, "Photo not found.");
    }

    public Resource loadExpenseProof(String fileName) {
        return load(expenseProofRoot, fileName, "Bill proof not found.");
    }

    private static Resource load(Path root, String fileName, String notFound) {
        String name = fileName == null ? "" : fileName.trim();
        if (name.isEmpty() || name.contains("..") || !name.matches(SAFE_NAME)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, notFound);
        }
        Path file = root.resolve(name).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, notFound);
        }
        return new FileSystemResource(file);
    }
}
