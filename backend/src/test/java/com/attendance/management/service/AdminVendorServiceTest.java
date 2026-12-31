package com.attendance.management.service;

import com.attendance.management.dto.AdminVendorInput;
import com.attendance.management.exception.DuplicateVendorBankAccountException;
import com.attendance.management.exception.InvalidFilterException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminVendorServiceTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);

    private static AdminVendorInput validInput(String name, String pan) {
        return new AdminVendorInput(
                name,
                "Catering",
                "9876543210",
                "Main Road, Pune",
                "INDIA",
                "WEST 1",
                "PUNE",
                "Baramati",
                List.of("Meal, Snack", "meal"),
                "123456789012",
                "SBIN0001234",
                "State Bank of India",
                pan,
                "36ABCDE1234F1Z5",
                true);
    }

    @Test
    void vendorContextResolvesOperationsManagerScopeFromSalesAreaMapping() {
        when(jdbc.queryForList(contains("FROM dbo.L2"))).thenReturn(List.of(
                Map.of("L2Id", "L2002", "L2Name", "WEST 1",
                        "L1Id", "L1001", "L1Name", "INDIA")));
        when(jdbc.queryForList(contains("FROM dbo.L3"))).thenReturn(List.of(
                Map.of("L3Id", "L30013", "L3Name", "NASHIK",
                        "L2Id", "L2002", "L2Name", "WEST 1"),
                Map.of("L3Id", "L30014", "L3Name", "PUNE",
                        "L2Id", "L2002", "L2Name", "WEST 1")));
        when(jdbc.queryForList(contains("FROM dbo.L4"))).thenReturn(List.of(
                Map.of("L4Id", "L400120", "L4Name", "Baramati",
                        "L3Id", "L30014", "L3Name", "PUNE")));
        when(jdbc.queryForList(contains("FROM dbo.UserAccessControlMapping"), any(Object[].class)))
                .thenReturn(List.of(Map.of("SalesArea",
                        "[{\"L1\":\"L1001\",\"L2\":\"L2002\",\"L3\":\"L30013\",\"L4\":\"\"},"
                                + "{\"L1\":\"L1001\",\"L2\":\"L2002\",\"L3\":\"L30014\",\"L4\":\"\"}]")));
        when(jdbc.queryForList(contains("FROM dbo.UserDetails"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "L1Name", "", "L2Name", "", "L3Name", "", "L4Name", "", "L5Name", "")));

        var context = new AdminVendorService(jdbc).vendorContext("Ajay", true);

        assertThat(context.operationsManager()).isTrue();
        assertThat(context.unitName()).isEqualTo("WEST 1");
        assertThat(context.squadName()).isNull();
        assertThat(context.territoryName()).isNull();
        assertThat(context.units()).containsExactly("WEST 1");
        assertThat(context.squads()).containsExactly("NASHIK", "PUNE");
        assertThat(context.territories()).isEmpty();
    }

    @Test
    void nonOperationsManagerContextIsNotUsedForVendorPrefill() {
        var context = new AdminVendorService(jdbc).vendorContext("Admin", false);

        assertThat(context.operationsManager()).isFalse();
        assertThat(context.units()).isEmpty();
        assertThat(context.squads()).isEmpty();
        assertThat(context.territories()).isEmpty();
    }

    @Test
    void suppliesAreSplitTrimmedAndDeduplicated() {
        assertThat(AdminVendorService.splitSupplies("Roling, Mat, Sound,Table,Chair,Snack"))
                .containsExactly("Roling", "Mat", "Sound", "Table", "Chair", "Snack");
        assertThat(AdminVendorService.splitSupplies("Tent ,xerox"))
                .containsExactly("Tent", "xerox");
        assertThat(AdminVendorService.splitSupplies("Meal, meal, , SNACK"))
                .containsExactly("Meal", "SNACK");
        assertThat(AdminVendorService.splitSupplies(null)).isEmpty();
        assertThat(AdminVendorService.splitSupplies("   ")).isEmpty();
    }

    @Test
    void activeFlagUnderstandsStoredTextValues() {
        assertThat(AdminVendorService.parseActive("1")).isTrue();
        assertThat(AdminVendorService.parseActive("true")).isTrue();
        assertThat(AdminVendorService.parseActive("0")).isFalse();
        assertThat(AdminVendorService.parseActive(null)).isFalse();
    }

    @Test
    void profileJsonIsParsedAndLegacyMongoRawIsIgnored() {
        String raw = """
                {"__vendorProfileVersion":1,"serviceTypeName":"Catering",
                 "mobile":"9876543210","address":"Main Road",
                 "bankAccountNumber":"123456789012","ifscCode":"SBIN0001234",
                 "bankName":"State Bank of India","panNumber":"ABCDE1234F",
                 "gstNumber":"36ABCDE1234F1Z5","legacyRaw":"{ \\"_id\\" : NumberLong(1) }"}
                """;
        AdminVendorService.VendorProfile profile = AdminVendorService.parseProfile(raw);
        assertThat(profile.extended()).isTrue();
        assertThat(profile.serviceTypeName()).isEqualTo("Catering");
        assertThat(profile.mobile()).isEqualTo("9876543210");
        assertThat(profile.bankAccountNumber()).isEqualTo("123456789012");
        assertThat(profile.ifscCode()).isEqualTo("SBIN0001234");
        assertThat(profile.panNumber()).isEqualTo("ABCDE1234F");
        assertThat(profile.gstNumber()).isEqualTo("36ABCDE1234F1Z5");
        assertThat(profile.legacyRaw()).contains("NumberLong(1)");

        AdminVendorService.VendorProfile legacy = AdminVendorService.parseProfile(
                "{ \"_id\" : NumberLong(1), \"VendorName\" : \"Legacy\" }");
        assertThat(legacy.extended()).isFalse();
        assertThat(legacy.serviceTypeName()).isNull();
    }

    @Test
    void profileJsonParsesBillsAndFindBillFileDecodesTheStoredFile() {
        String raw = """
                {"__vendorProfileVersion":1,"serviceTypeName":"Catering",
                 "bills":[{"id":"BILL-ONE","fileName":"Sales-158.pdf",
                 "mimeType":"application/pdf","sizeBytes":5,"amount":1500.5,
                 "uploadedAt":"2026-12-28T10:00:00.000+0530",
                 "contentBase64":"aGVsbG8="}]}
                """;
        AdminVendorService.VendorProfile profile = AdminVendorService.parseProfile(raw);
        assertThat(profile.bills()).hasSize(1);
        assertThat(profile.bills().getFirst().fileName()).isEqualTo("Sales-158.pdf");
        assertThat(profile.bills().getFirst().amount()).isEqualTo(1500.5);

        when(jdbc.queryForList(contains("SELECT __mongo_raw"), eq("42")))
                .thenReturn(List.of(Map.of("__mongo_raw", raw)));

        AdminVendorService.VendorBillFile file =
                new AdminVendorService(jdbc).findBillFile("42", "BILL-ONE");
        assertThat(file.fileName()).isEqualTo("Sales-158.pdf");
        assertThat(file.mimeType()).isEqualTo("application/pdf");
        assertThat(file.bytes()).isEqualTo("hello".getBytes(StandardCharsets.UTF_8));
        assertThat(new AdminVendorService(jdbc).findBillFile("42", "MISSING")).isNull();
    }

    @Test
    void creatingVendorStoresNewBillWithAmountInProfileJson() {
        when(jdbc.queryForObject(contains("SELECT COUNT(*) FROM dbo.Vendors"),
                eq(Integer.class), eq("Bill Vendor"))).thenReturn(0);
        when(jdbc.queryForObject(contains("$.panNumber"),
                eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForObject(contains("MAX(TRY_CAST(LTRIM(RTRIM(_id))"), eq(Integer.class)))
                .thenReturn(400);
        when(jdbc.queryForObject(contains("MAX(TRY_CAST(SUBSTRING"), eq(Integer.class)))
                .thenReturn(400);

        AdminVendorInput input = new AdminVendorInput(
                "Bill Vendor", "Catering", "", "", "", "", "", "", List.of(),
                "123456789012", "SBIN0001234", "State Bank of India",
                "ABCDE1234F", "", true, null,
                List.of(new com.attendance.management.dto.VendorBillInput(
                        "Sales-158.pdf",
                        "application/pdf",
                        Base64.getEncoder().encodeToString("hello".getBytes(StandardCharsets.UTF_8)),
                        5L,
                        1500.50,
                        null)));

        new AdminVendorService(jdbc).saveVendor(null, input);

        org.mockito.ArgumentCaptor<Object[]> captor =
                org.mockito.ArgumentCaptor.forClass(Object[].class);
        verify(jdbc).update(contains("INSERT INTO dbo.Vendors"), captor.capture());
        Object[] arguments = captor.getValue();
        String profileJson = String.valueOf(arguments[arguments.length - 1]);
        assertThat(profileJson).contains("\"bills\":[");
        assertThat(profileJson).contains("Sales-158.pdf");
        assertThat(profileJson).contains("\"amount\":1500.5");
    }

    @Test
    void blankVendorNameIsRejectedBeforeAnyDatabaseCall() {
        AdminVendorService service = new AdminVendorService(jdbc);
        AdminVendorInput input = new AdminVendorInput(
                "   ", "Catering", "", "", "", "", "", "", List.of("Meal"),
                "123456789012", "SBIN0001234", "State Bank of India", "ABCDE1234F", "", true);

        assertThatThrownBy(() -> service.saveVendor(null, input))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Please enter Vendor Name");
    }

    @Test
    void invalidFormatsAreRejected() {
        AdminVendorService service = new AdminVendorService(jdbc);

        assertThatThrownBy(() -> service.saveVendor(null, new AdminVendorInput(
                "New Vendor", "", "", "", "", "", "", "", List.of(),
                "123456789012", "SBIN0001234", "State Bank of India", "ABCDE1234F", "", true)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Please select Type of service");

        assertThatThrownBy(() -> service.saveVendor(null, new AdminVendorInput(
                "New Vendor", "Catering", "12345", "", "", "", "", "", List.of(),
                "123456789012", "SBIN0001234", "State Bank of India", "ABCDE1234F", "", true)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Mobile must be a 10-digit number starting with 6-9.");

        assertThatThrownBy(() -> service.saveVendor(null, new AdminVendorInput(
                "New Vendor", "Catering", "", "", "", "", "", "", List.of(),
                "12345", "SBIN0001234", "State Bank of India", "ABCDE1234F", "", true)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Bank account number must contain 9 to 18 digits.");

        assertThatThrownBy(() -> service.saveVendor(null, new AdminVendorInput(
                "New Vendor", "Catering", "", "", "", "", "", "", List.of(),
                "123456789012", "BADIFSC", "State Bank of India", "ABCDE1234F", "", true)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("IFSC code must look like SBIN0001234.");

        assertThatThrownBy(() -> service.saveVendor(null, new AdminVendorInput(
                "New Vendor", "Catering", "", "", "", "", "", "", List.of(),
                "123456789012", "SBIN0001234", "State Bank of India", "BADPAN", "", true)))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("PAN number must look like ABCDE1234F.");
    }

    @Test
    void creatingAVendorResolvesGeoIdsValidatesUniquenessAndStoresProfile() {
        when(jdbc.queryForObject(contains("SELECT COUNT(*) FROM dbo.Vendors"),
                eq(Integer.class), eq("New Vendor"))).thenReturn(0);
        when(jdbc.queryForObject(contains("$.panNumber"),
                eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForObject(contains("$.gstNumber"),
                eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForObject(contains("MAX(TRY_CAST(LTRIM(RTRIM(_id))"), eq(Integer.class)))
                .thenReturn(311);
        when(jdbc.queryForObject(contains("MAX(TRY_CAST(SUBSTRING"), eq(Integer.class)))
                .thenReturn(311);
        when(jdbc.queryForList(contains("FROM dbo.L1"), any(Object[].class)))
                .thenReturn(List.of(Map.of("L1Id", "L1001", "L1Name", "INDIA")));
        when(jdbc.queryForList(contains("FROM dbo.L2"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "L2Id", "L2002", "L2Name", "WEST 1", "L1Id", "L1001", "L1Name", "INDIA")));
        when(jdbc.queryForList(contains("FROM dbo.L3"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "L3Id", "L30014", "L3Name", "PUNE", "L2Id", "L2002", "L2Name", "WEST 1")));
        when(jdbc.queryForList(contains("FROM dbo.L4"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "L4Id", "L400120", "L4Name", "Baramati", "L3Id", "L30014", "L3Name", "PUNE")));

        AdminVendorService service = new AdminVendorService(jdbc);
        service.saveVendor(null, validInput("New Vendor", "ABCDE1234F"));

        verify(jdbc).update(contains("INSERT INTO dbo.Vendors"), any(Object[].class));
    }

    @Test
    void creatingAVendorWithoutPanAndGstIsAllowed() {
        String name = "Vendor Without Tax";
        when(jdbc.queryForObject(contains("SELECT COUNT(*) FROM dbo.Vendors"),
                eq(Integer.class), eq(name))).thenReturn(0);
        when(jdbc.queryForObject(contains("MAX(TRY_CAST(LTRIM(RTRIM(_id))"), eq(Integer.class)))
                .thenReturn(311);
        when(jdbc.queryForObject(contains("MAX(TRY_CAST(SUBSTRING"), eq(Integer.class)))
                .thenReturn(311);
        when(jdbc.queryForList(contains("FROM dbo.L1"), any(Object[].class)))
                .thenReturn(List.of(Map.of("L1Id", "L1001", "L1Name", "INDIA")));
        when(jdbc.queryForList(contains("FROM dbo.L2"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "L2Id", "L2002", "L2Name", "WEST 1", "L1Id", "L1001", "L1Name", "INDIA")));
        when(jdbc.queryForList(contains("FROM dbo.L3"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "L3Id", "L30014", "L3Name", "PUNE", "L2Id", "L2002", "L2Name", "WEST 1")));
        when(jdbc.queryForList(contains("FROM dbo.L4"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "L4Id", "L400120", "L4Name", "Baramati", "L3Id", "L30014", "L3Name", "PUNE")));

        AdminVendorInput noTax = new AdminVendorInput(
                name, "Catering", "9876543210", "Main Road, Pune", "INDIA", "WEST 1", "PUNE",
                "Baramati", List.of("Meal, Snack"), "123456789012", "SBIN0001234",
                "State Bank of India", "", "", true);

        AdminVendorService service = new AdminVendorService(jdbc);
        service.saveVendor(null, noTax);

        verify(jdbc).update(contains("INSERT INTO dbo.Vendors"), any(Object[].class));
    }

    @Test
    void creatingAVendorWithExistingBankAccountAndIfscIsRejected() {
        when(jdbc.queryForList(contains("$.bankAccountNumber"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "_id", "42",
                        "VendorId", "VID00042",
                        "VendorName", "Existing Vendor")));

        AdminVendorService service = new AdminVendorService(jdbc);
        AdminVendorInput input = new AdminVendorInput(
                "New Vendor", "Catering", "9876543210", "Main Road, Pune",
                "INDIA", "WEST 1", "PUNE", "Baramati", List.of("Meal"),
                "123456789012", "sbin0001234", "State Bank of India",
                "ABCDE1234F", "36ABCDE1234F1Z5", true);

        assertThatThrownBy(() -> service.saveVendor(null, input))
                .isInstanceOfSatisfying(DuplicateVendorBankAccountException.class, ex -> {
                    assertThat(ex.getMessage()).isEqualTo(
                            "Bank account 123456789012 with IFSC SBIN0001234 is already registered to Existing Vendor (VID00042). Use the existing vendor to add the bill.");
                    assertThat(ex.existingVendorId()).isEqualTo("42");
                    assertThat(ex.existingVendorCode()).isEqualTo("VID00042");
                    assertThat(ex.existingVendorName()).isEqualTo("Existing Vendor");
                });

        verify(jdbc).queryForList(
                contains("$.bankAccountNumber"),
                eq("123456789012"),
                eq("SBIN0001234"),
                eq(""));
        verify(jdbc, never()).update(contains("INSERT INTO dbo.Vendors"), any(Object[].class));
    }

    @Test
    void editingAVendorCannotUseAnotherVendorsBankAccountAndIfsc() {
        when(jdbc.queryForList(contains("WHERE _id = ?"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "VendorName", "Current Vendor",
                        "L1Id", "", "L1Name", "", "L2Id", "", "L2Name", "",
                        "L3Id", "", "L3Name", "", "L4Id", "", "L4Name", "",
                        "__mongo_raw", "{}")));
        when(jdbc.queryForList(contains("$.bankAccountNumber"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "_id", "99",
                        "VendorId", "VID00099",
                        "VendorName", "Other Vendor")));

        AdminVendorService service = new AdminVendorService(jdbc);
        AdminVendorInput input = new AdminVendorInput(
                "Current Vendor", "Catering", "9876543210", "Main Road, Pune",
                "", "", "", "", List.of("Meal"),
                "123456789012", "SBIN0001234", "State Bank of India",
                "ABCDE1234F", "36ABCDE1234F1Z5", true);

        assertThatThrownBy(() -> service.saveVendor("42", input))
                .isInstanceOfSatisfying(DuplicateVendorBankAccountException.class, ex -> {
                    assertThat(ex.getMessage()).isEqualTo(
                            "Bank account 123456789012 with IFSC SBIN0001234 is already registered to Other Vendor (VID00099). Use the existing vendor to add the bill.");
                    assertThat(ex.existingVendorId()).isEqualTo("99");
                    assertThat(ex.existingVendorCode()).isEqualTo("VID00099");
                    assertThat(ex.existingVendorName()).isEqualTo("Other Vendor");
                });

        verify(jdbc).queryForList(
                contains("$.bankAccountNumber"),
                eq("123456789012"),
                eq("SBIN0001234"),
                eq("42"));
        verify(jdbc, never()).update(contains("UPDATE dbo.Vendors"), any(Object[].class));
    }

    @Test
    void editingAVendorKeepsItsOwnBankAccountAndIfsc() {
        when(jdbc.queryForList(contains("WHERE _id = ?"), any(Object[].class)))
                .thenReturn(List.of(Map.of(
                        "VendorName", "Current Vendor",
                        "L1Id", "", "L1Name", "", "L2Id", "", "L2Name", "",
                        "L3Id", "", "L3Name", "", "L4Id", "", "L4Name", "",
                        "__mongo_raw", "{}")));
        when(jdbc.queryForList(contains("$.bankAccountNumber"), any(Object[].class)))
                .thenReturn(List.of());
        when(jdbc.update(contains("UPDATE dbo.Vendors"), any(Object[].class))).thenReturn(1);

        AdminVendorService service = new AdminVendorService(jdbc);
        AdminVendorInput input = new AdminVendorInput(
                "Current Vendor", "Catering", "9876543210", "Main Road, Pune",
                "", "", "", "", List.of("Meal"),
                "123456789012", "SBIN0001234", "State Bank of India",
                "ABCDE1234F", "36ABCDE1234F1Z5", true);

        service.saveVendor("42", input);

        verify(jdbc).queryForList(
                contains("$.bankAccountNumber"),
                eq("123456789012"),
                eq("SBIN0001234"),
                eq("42"));
        verify(jdbc).update(contains("UPDATE dbo.Vendors"), any(Object[].class));
    }
}
