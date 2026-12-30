package com.attendance.management.dto;

/** New bill supplied while creating or updating a vendor. */
public record VendorBillInput(
        String fileName,
        String mimeType,
        String contentBase64,
        Long sizeBytes,
        Double amount,
        String uploadedAt
) {
}
