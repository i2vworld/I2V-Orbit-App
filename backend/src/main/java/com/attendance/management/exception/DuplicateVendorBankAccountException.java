package com.attendance.management.exception;

/**
 * Raised when a vendor save would duplicate an existing bank account number
 * and IFSC pair. Carries the existing vendor identity so the client can open
 * that vendor directly.
 */
public class DuplicateVendorBankAccountException extends InvalidFilterException {

    private final String existingVendorId;
    private final String existingVendorCode;
    private final String existingVendorName;

    public DuplicateVendorBankAccountException(String message,
                                               String existingVendorId,
                                               String existingVendorCode,
                                               String existingVendorName) {
        super(message);
        this.existingVendorId = existingVendorId;
        this.existingVendorCode = existingVendorCode;
        this.existingVendorName = existingVendorName;
    }

    public String existingVendorId() {
        return existingVendorId;
    }

    public String existingVendorCode() {
        return existingVendorCode;
    }

    public String existingVendorName() {
        return existingVendorName;
    }
}
