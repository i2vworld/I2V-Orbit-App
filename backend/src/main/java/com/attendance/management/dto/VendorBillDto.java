package com.attendance.management.dto;

/** Metadata for one bill attached to a vendor. File bytes are served separately. */
public record VendorBillDto(
        String id,
        String fileName,
        String mimeType,
        long sizeBytes,
        double amount,
        String uploadedAt,
        boolean hasFile
) {
}
