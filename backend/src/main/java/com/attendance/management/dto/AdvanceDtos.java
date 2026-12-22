package com.attendance.management.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** DTOs for the Event Advances workspace. */
public final class AdvanceDtos {

    private AdvanceDtos() {
    }

    public record LocationOption(
            String id,
            String fotName,
            String territoryName,
            String squadName,
            String unitName,
            String countryName) {
    }

    public record VendorOption(
            String id,
            String name,
            String mobile,
            String gstin) {
    }

    public record Counts(
            long myEvents,
            long pendingMyApproval,
            long toDisburse,
            long toReview,
            long allEvents) {
    }

    public record Notification(
            String id,
            String eventId,
            String eventCode,
            String title,
            String type,
            String typeLabel,
            String requester,
            String statusLabel,
            LocalDate onDate,
            String sortAt,
            boolean actionable) {
    }

    public record EventSummary(
            String id,
            String eventCode,
            String title,
            String fotId,
            String fotName,
            String territoryName,
            String squadName,
            String unitName,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal requestedAmount,
            BigDecimal approvedAmount,
            BigDecimal totalDisbursed,
            BigDecimal totalPaidToVendors,
            BigDecimal balance,
            String status,
            String createdBy,
            String createdByName,
            LocalDateTime createdOn) {
    }

    public record ListPage(
            List<EventSummary> items,
            int page,
            int pageSize,
            long totalCount) {
    }

    public record FileMeta(
            String id,
            String kind,
            String fileName,
            String contentType,
            long sizeBytes) {
    }

    public record ActionEntry(
            String id,
            String action,
            String fromStatus,
            String toStatus,
            String byUserName,
            String byName,
            LocalDateTime onDate,
            String remarks) {
    }

    public record DisbursementEntry(
            String id,
            BigDecimal amount,
            LocalDate disbursedOn,
            String paymentMode,
            String referenceNo,
            String receivedBy,
            String receivedByName,
            String remarks,
            String recordedBy,
            String recordedByName,
            LocalDateTime recordedOn) {
    }

    public record ActivityTag(
            String id,
            LocalDate date,
            String label,
            String detail) {
    }

    public record VendorPaymentEntry(
            String id,
            String vendorId,
            String vendorName,
            String vendorMobile,
            String vendorGstin,
            BigDecimal amount,
            LocalDate paymentDate,
            String paymentMode,
            String referenceNo,
            String billNumber,
            LocalDate billDate,
            boolean gstIncluded,
            String remarks,
            List<FileMeta> files,
            List<ActivityTag> activities,
            String recordedBy,
            String recordedByName,
            LocalDateTime recordedOn) {
    }

    public record EventPermissions(
            boolean edit,
            boolean delete,
            boolean submit,
            boolean decide,
            boolean disburse,
            boolean managePayments,
            boolean submitSettlement,
            boolean close) {
    }

    public record EventDetail(
            String id,
            String eventCode,
            String title,
            String purpose,
            String fotId,
            String fotName,
            String territoryName,
            String squadName,
            String unitName,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal requestedAmount,
            BigDecimal approvedAmount,
            BigDecimal totalDisbursed,
            BigDecimal totalPaidToVendors,
            BigDecimal balance,
            String status,
            String createdBy,
            String createdByName,
            LocalDateTime createdOn,
            LocalDateTime submittedOn,
            LocalDateTime approvedOn,
            String approvedBy,
            String approvedByName,
            LocalDateTime settlementSubmittedOn,
            String settlementRemarks,
            LocalDateTime closedOn,
            String closedBy,
            String closedByName,
            List<FileMeta> attachments,
            List<ActionEntry> actions,
            List<DisbursementEntry> disbursements,
            List<VendorPaymentEntry> vendorPayments,
            EventPermissions can) {
    }

    public record ActivityOption(
            String id,
            LocalDate date,
            String label,
            String detail,
            String village,
            String officerName,
            String growers) {
    }

    public record DownloadFile(
            String fileName,
            String contentType,
            byte[] bytes) {
    }

    public record UpsertRequest(
            String title,
            String fotId,
            String purpose,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal requestedAmount,
            Boolean submit,
            List<String> keepAttachmentIds) {
    }

    public record DecisionRequest(
            String decision,
            BigDecimal approvedAmount,
            String remarks) {
    }

    public record DisbursementRequest(
            BigDecimal amount,
            LocalDate disbursedOn,
            String paymentMode,
            String referenceNo,
            String receivedBy,
            String remarks) {
    }

    public record VendorPaymentRequest(
            String vendorId,
            String vendorName,
            String vendorMobile,
            String vendorGstin,
            BigDecimal amount,
            LocalDate paymentDate,
            String paymentMode,
            String referenceNo,
            String billNumber,
            LocalDate billDate,
            Boolean gstIncluded,
            String remarks,
            List<String> taggedActivityIds) {
    }

    public record SettlementRequest(String remarks) {
    }

    public record CloseRequest(String remarks) {
    }
}
