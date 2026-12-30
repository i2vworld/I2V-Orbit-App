package com.attendance.management.service;

import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Local file storage for expense bill proofs. The existing dbo.Expense text
 * columns store references to the files; no new database table is required.
 */
@Service
public class ExpenseProofStorageService {

    public static final String URL_PREFIX = "/api/mobile/workspace/expenses/proofs/";
    public static final int MAX_PROOFS = 3;

    private static final long MAX_PHOTO_BYTES = 10L * 1024L * 1024L;
    private static final String SAFE_NAME = "[A-Za-z0-9][A-Za-z0-9._-]*";

    private final Path uploadRoot;

    public ExpenseProofStorageService(
            @Value("${app.expense-proof.upload-dir:uploads/expense-proofs}") String uploadDir) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    /** Validates the selected bill photos (count, non-empty, size and content type). */
    public void validate(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            return;
        }
        int count = 0;
        for (MultipartFile file : files) {
            if (file != null) {
                count++;
            }
        }
        if (count > MAX_PROOFS) {
            throw new InvalidFilterException("A maximum of 3 bill photos is allowed.");
        }
        for (MultipartFile file : files) {
            if (file == null) {
                continue;
            }
            if (file.isEmpty()) {
                throw new InvalidFilterException(
                        "Each selected bill photo must contain an image.");
            }
            if (file.getSize() > MAX_PHOTO_BYTES) {
                throw new InvalidFilterException(
                        "Each bill photo must be 10 MB or smaller.");
            }
            String type = trim(file.getContentType()).toLowerCase(Locale.ROOT);
            if (!(type.equals("image/jpeg") || type.equals("image/jpg")
                    || type.equals("image/png") || type.equals("image/webp"))) {
                throw new InvalidFilterException(
                        "Bill photos must be JPEG, PNG or WEBP images.");
            }
        }
    }

    /** Stores the given files and returns their public proof URLs. */
    public List<String> storeAll(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            return List.of();
        }
        List<String> urls = new ArrayList<>();
        List<Path> created = new ArrayList<>();
        try {
            Files.createDirectories(uploadRoot);
            for (MultipartFile file : files) {
                if (file == null) {
                    continue;
                }
                String storedName = storedFileName(file);
                Path target = uploadRoot.resolve(storedName).normalize();
                if (!target.startsWith(uploadRoot)) {
                    throw new InvalidFilterException("Invalid bill photo filename.");
                }
                Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
                created.add(target);
                registerRollbackCleanup(target);
                urls.add(URL_PREFIX + storedName);
            }
            return urls;
        } catch (IOException ex) {
            deletePaths(created);
            throw new InvalidFilterException("Bill photos could not be stored.");
        } catch (RuntimeException ex) {
            deletePaths(created);
            throw ex;
        }
    }

    /** Loads a stored proof by its file name with strict path traversal checks. */
    public Resource load(String fileName) {
        String name = trim(fileName);
        if (name.isEmpty() || name.contains("..") || !name.matches(SAFE_NAME)) {
            throw new ResourceNotFoundException("Proof not found.");
        }
        Path file = uploadRoot.resolve(name).normalize();
        if (!file.startsWith(uploadRoot) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Proof not found.");
        }
        return new FileSystemResource(file);
    }

    /** Best-effort removal of newly written files after a failed submit. */
    public void deleteUrls(List<String> urls) {
        if (urls == null) {
            return;
        }
        List<Path> paths = new ArrayList<>();
        for (String url : urls) {
            if (url == null || !url.startsWith(URL_PREFIX)) {
                continue;
            }
            String name = url.substring(URL_PREFIX.length());
            if (name.isEmpty() || name.contains("..") || !name.matches(SAFE_NAME)) {
                continue;
            }
            Path file = uploadRoot.resolve(name).normalize();
            if (file.startsWith(uploadRoot)) {
                paths.add(file);
            }
        }
        deletePaths(paths);
    }

    private void deletePaths(List<Path> paths) {
        for (Path path : paths) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
                // Best effort.
            }
        }
    }

    private void registerRollbackCleanup(Path file) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    try {
                        Files.deleteIfExists(file);
                    } catch (IOException ignored) {
                        // Best effort.
                    }
                }
            }
        });
    }

    private static String storedFileName(MultipartFile file) {
        String ext = imageExtension(file.getOriginalFilename());
        if (ext == null) {
            ext = extensionForType(file.getContentType());
        }
        return UUID.randomUUID().toString().replace("-", "") + "." + ext;
    }

    private static String imageExtension(String originalName) {
        String name = trim(originalName);
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (ext.equals("jpg") || ext.equals("jpeg") || ext.equals("png")
                    || ext.equals("webp")) {
                return ext;
            }
        }
        return null;
    }

    private static String extensionForType(String contentType) {
        String type = trim(contentType).toLowerCase(Locale.ROOT);
        return switch (type) {
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> "jpg";
        };
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
