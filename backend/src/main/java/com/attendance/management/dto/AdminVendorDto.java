package com.attendance.management.dto;

import java.util.List;

/**
 * One vendor row for the Admin -> Vendors table and vendor dialog.
 *
 * <p>The original database columns hold the vendor name, supplies, location
 * hierarchy and active flag. Service type, contact, bank and tax details are
 * stored as a small JSON profile in the existing __mongo_raw column because
 * the application's database login cannot alter the legacy table schema.</p>
 */
public record AdminVendorDto(
        String id,
        String vendorId,
        String vendorName,
        String serviceTypeName,
        String mobile,
        String address,
        String country,
        String unit,
        String squad,
        String territory,
        List<String> supplies,
        String bankAccountNumber,
        String ifscCode,
        String bankName,
        String panNumber,
        String gstNumber,
        boolean active,
        List<VendorBillDto> bills,
        double totalBillAmount
) {
    public AdminVendorDto(
            String id,
            String vendorId,
            String vendorName,
            String serviceTypeName,
            String mobile,
            String address,
            String country,
            String unit,
            String squad,
            String territory,
            List<String> supplies,
            String bankAccountNumber,
            String ifscCode,
            String bankName,
            String panNumber,
            String gstNumber,
            boolean active
    ) {
        this(id, vendorId, vendorName, serviceTypeName, mobile, address,
                country, unit, squad, territory, supplies, bankAccountNumber,
                ifscCode, bankName, panNumber, gstNumber, active,
                List.of(), 0.0);
    }
}
