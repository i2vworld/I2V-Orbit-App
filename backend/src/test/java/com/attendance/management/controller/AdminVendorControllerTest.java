package com.attendance.management.controller;

import com.attendance.management.dto.AdminVendorDto;
import com.attendance.management.dto.AdminVendorInput;
import com.attendance.management.exception.DuplicateVendorBankAccountException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.service.AdminVendorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminVendorController.class)
class AdminVendorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminVendorService adminVendorService;

    @Test
    void vendorsReturnMappedRows() throws Exception {
        when(adminVendorService.vendors()).thenReturn(List.of(
                new AdminVendorDto("1", "VID00001", "Aai Saheb Advertising", "Catering",
                        "9876543210", "Main Road, Pune", "INDIA", "WEST 1", "PUNE", "Baramati",
                        List.of("Meal"), "123456789012", "SBIN0001234", "State Bank of India",
                        "ABCDE1234F", "36ABCDE1234F1Z5", true),
                new AdminVendorDto("2", "VID00002", "Aaradhya Bhojnalay", null,
                        null, null, null, null, "PUNE", "Satara",
                        List.of("Snack", "Meal"), null, null, null, null, null, false)));

        mockMvc.perform(get("/api/admin/vendors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].vendorId").value("VID00001"))
                .andExpect(jsonPath("$[0].vendorName").value("Aai Saheb Advertising"))
                .andExpect(jsonPath("$[0].serviceTypeName").value("Catering"))
                .andExpect(jsonPath("$[0].mobile").value("9876543210"))
                .andExpect(jsonPath("$[0].country").value("INDIA"))
                .andExpect(jsonPath("$[0].unit").value("WEST 1"))
                .andExpect(jsonPath("$[0].squad").value("PUNE"))
                .andExpect(jsonPath("$[0].territory").value("Baramati"))
                .andExpect(jsonPath("$[0].supplies[0]").value("Meal"))
                .andExpect(jsonPath("$[0].bankAccountNumber").value("123456789012"))
                .andExpect(jsonPath("$[0].ifscCode").value("SBIN0001234"))
                .andExpect(jsonPath("$[0].bankName").value("State Bank of India"))
                .andExpect(jsonPath("$[0].panNumber").value("ABCDE1234F"))
                .andExpect(jsonPath("$[0].gstNumber").value("36ABCDE1234F1Z5"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].active").value(false))
                .andExpect(jsonPath("$[1].supplies.length()").value(2));
    }

    @Test
    void contextReturnsOperationsManagerScope() throws Exception {
        when(adminVendorService.vendorContext("ajay", true))
                .thenReturn(new com.attendance.management.dto.VendorContextDto(
                        true, "WEST 1", null, null,
                        List.of("WEST 1"), List.of("PUNE", "SOLAPUR"), List.of()));

        var access = new com.attendance.management.security.WorkspaceAccess(
                "ajay",
                com.attendance.management.security.WorkspaceRole.OPERATIONS_MANAGER,
                false,
                java.util.Set.of("ajay"),
                null,
                null);
        var authentication = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                access, "test-token");

        mockMvc.perform(get("/api/admin/vendors/context").principal(authentication))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operationsManager").value(true))
                .andExpect(jsonPath("$.unitName").value("WEST 1"))
                .andExpect(jsonPath("$.squads[0]").value("PUNE"))
                .andExpect(jsonPath("$.territories.length()").value(0));
    }

    @Test
    void creatingAVendorDelegatesToTheService() throws Exception {
        mockMvc.perform(post("/api/admin/vendors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vendorName":"New Vendor","serviceTypeName":"Catering",
                                 "mobile":"9876543210","address":"Main Road",
                                 "country":"INDIA","unit":"WEST 1","squad":"PUNE","territory":"Pune",
                                 "supplies":["Meal","Snack"],
                                 "bankAccountNumber":"123456789012","ifscCode":"SBIN0001234",
                                 "bankName":"State Bank of India","panNumber":"ABCDE1234F",
                                 "gstNumber":"36ABCDE1234F1Z5","active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        verify(adminVendorService).saveVendor(isNull(), any(AdminVendorInput.class));
    }

    @Test
    void updatingAVendorUsesTheRowId() throws Exception {
        mockMvc.perform(put("/api/admin/vendors/42")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vendorName":"Edited Vendor","serviceTypeName":"Catering",
                                 "mobile":"","address":"","country":"","unit":"","squad":"",
                                 "territory":"","supplies":["Tent"],
                                 "bankAccountNumber":"123456789012","ifscCode":"SBIN0001234",
                                 "bankName":"State Bank of India","panNumber":"ABCDE1234F",
                                 "gstNumber":"","active":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saved").value(true));

        verify(adminVendorService).saveVendor(eq("42"), any(AdminVendorInput.class));
    }

    @Test
    void duplicateBankAccountReturnsExistingVendorDetails() throws Exception {
        doThrow(new DuplicateVendorBankAccountException(
                "Bank account 123456789012 with IFSC SBIN0001234 is already registered to SHREE GANESH CATERERS (VID00312). Use the existing vendor to add the bill.",
                "312", "VID00312", "SHREE GANESH CATERERS"))
                .when(adminVendorService).saveVendor(isNull(), any(AdminVendorInput.class));

        mockMvc.perform(post("/api/admin/vendors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vendorName":"Duplicate","serviceTypeName":"Catering",
                                 "supplies":[],"bankAccountNumber":"123456789012",
                                 "ifscCode":"SBIN0001234","bankName":"State Bank of India",
                                 "panNumber":"ABCDE1234F","active":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "Bank account 123456789012 with IFSC SBIN0001234 is already registered to SHREE GANESH CATERERS (VID00312). Use the existing vendor to add the bill."))
                .andExpect(jsonPath("$.existingVendorId").value("312"))
                .andExpect(jsonPath("$.existingVendorCode").value("VID00312"))
                .andExpect(jsonPath("$.existingVendorName").value("SHREE GANESH CATERERS"));
    }

    @Test
    void billFileEndpointStreamsStoredBillContent() throws Exception {
        byte[] bytes = "hello bill".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        when(adminVendorService.findBillFile("42", "BILL-ONE"))
                .thenReturn(new AdminVendorService.VendorBillFile(
                        "Sales-158.pdf", "application/pdf", bytes));

        mockMvc.perform(get("/api/admin/vendors/42/bills/BILL-ONE/file"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(bytes));
    }

    @Test
    void missingBillFileEndpointReturnsNotFound() throws Exception {
        when(adminVendorService.findBillFile("42", "MISSING")).thenReturn(null);

        mockMvc.perform(get("/api/admin/vendors/42/bills/MISSING/file"))
                .andExpect(status().isNotFound());
    }

    @Test
    void validationProblemsReturnProblemDetail() throws Exception {
        doThrow(new InvalidFilterException("Please enter Vendor Name"))
                .when(adminVendorService).saveVendor(isNull(), any(AdminVendorInput.class));

        mockMvc.perform(post("/api/admin/vendors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"vendorName":"","serviceTypeName":"","supplies":[],
                                 "bankAccountNumber":"","ifscCode":"","bankName":"",
                                 "panNumber":"","active":true}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid filter"))
                .andExpect(jsonPath("$.detail").value("Please enter Vendor Name"));
    }
}
