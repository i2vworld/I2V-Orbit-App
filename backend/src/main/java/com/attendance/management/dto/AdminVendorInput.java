package com.attendance.management.dto;

import java.util.List;

/**
 * Form payload for creating or updating a vendor in Admin -> Vendors.
 */
public record AdminVendorInput(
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
        Double billAmount,
        List<VendorBillInput> newBills
) {
    public AdminVendorInput(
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
        this(vendorName, serviceTypeName, mobile, address, country, unit,
                squad, territory, supplies, bankAccountNumber, ifscCode,
                bankName, panNumber, gstNumber, active, null, List.of());
    }
}
