package com.attendance.management.service;

import com.attendance.management.dto.AdvanceDtos;
import com.attendance.management.repository.AdvanceRepository;
import com.attendance.management.repository.AdvanceRepository.VendorRecord;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdvanceServiceTest {

    private InMemoryAdvanceRepository repository;
    private AdvanceService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryAdvanceRepository();
        service = new AdvanceService(repository);
    }

    @AfterEach
    void clearScope() {
        SecurityContextHolder.clearContext();
    }

    private static void use(String username, WorkspaceRole role) {
        WorkspaceAccess access = switch (role) {
            case ADMIN -> WorkspaceAccess.admin(username);
            case EMPLOYEE -> WorkspaceAccess.employee(username);
            default -> new WorkspaceAccess(username, role, false, Set.of(username), null, null);
        };
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(access, "test-token"));
    }

    private static MockMultipartFile file(String name, String type) {
        return new MockMultipartFile("files", name, type, ("file-" + name).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void fullAdvanceWorkflowHonoursRolesAndNoSelfApproval() {
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        AdvanceDtos.EventDetail created = service.create(
                new AdvanceDtos.UpsertRequest(
                        "Farmer meeting", "L5-1", "Activity spend",
                        LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 24),
                        new BigDecimal("10000"), true, null),
                List.of(file("approval.png", "image/png")));

        assertThat(created.eventCode()).isEqualTo("ADV-2026-00001");
        assertThat(created.status()).isEqualTo("PendingApproval");
        assertThat(created.createdBy()).isEqualTo("om");
        assertThat(created.createdByName()).isEqualTo("Maya Manager");
        assertThat(created.attachments()).hasSize(1);
        assertThat(created.actions()).extracting(AdvanceDtos.ActionEntry::action)
                .containsExactly("Submitted");
        assertThat(created.can().decide()).isFalse();
        assertThat(created.can().submit()).isFalse();

        // The owner cannot approve their own event.
        assertThatThrownBy(() -> service.decide(created.id(),
                new AdvanceDtos.DecisionRequest("approve", null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("raised yourself");

        // Field Officers and Supervisors cannot raise events under the agreed role split.
        use("u1", WorkspaceRole.EMPLOYEE);
        assertThatThrownBy(() -> service.create(
                new AdvanceDtos.UpsertRequest(
                        "Other", "L5-1", "Purpose", LocalDate.of(2026, 12, 22),
                        LocalDate.of(2026, 12, 24), new BigDecimal("100"), false, null),
                List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only Operations Managers");
        use("sup", WorkspaceRole.SUPERVISOR);
        assertThatThrownBy(() -> service.create(
                new AdvanceDtos.UpsertRequest(
                        "Supervisor event", "L5-1", "Purpose", LocalDate.of(2026, 12, 22),
                        LocalDate.of(2026, 12, 24), new BigDecimal("100"), false, null),
                List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only Operations Managers");

        // Project Managers review and approve Operations Manager events.
        use("pm", WorkspaceRole.PROJECT_MANAGER);
        AdvanceDtos.EventDetail approved = service.decide(created.id(),
                new AdvanceDtos.DecisionRequest("approve", new BigDecimal("9000"), "Approved 9000"));
        assertThat(approved.status()).isEqualTo("Approved");
        assertThat(approved.approvedAmount()).isEqualByComparingTo("9000");
        assertThat(approved.approvedBy()).isEqualTo("pm");
        assertThat(approved.can().disburse()).isFalse();
        assertThat(approved.can().decide()).isFalse();

        // Finance owns disbursement and closing; Admin cannot raise or pay.
        use("fin", WorkspaceRole.FINANCE);
        AdvanceDtos.Counts financeCounts = service.counts();
        assertThat(financeCounts.toDisburse()).isEqualTo(1);
        assertThat(service.get(created.id()).can().disburse()).isTrue();
        assertThatThrownBy(() -> service.create(
                new AdvanceDtos.UpsertRequest(
                        "Finance-raised", "L5-1", "Purpose", LocalDate.of(2026, 12, 22),
                        LocalDate.of(2026, 12, 24), new BigDecimal("100"), false, null),
                List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only Operations Managers");

        use("admin", WorkspaceRole.ADMIN);
        assertThatThrownBy(() -> service.create(
                new AdvanceDtos.UpsertRequest(
                        "Admin-raised", "L5-1", "Purpose", LocalDate.of(2026, 12, 22),
                        LocalDate.of(2026, 12, 24), new BigDecimal("100"), false, null),
                List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only Operations Managers");
        assertThatThrownBy(() -> service.addDisbursement(created.id(),
                new AdvanceDtos.DisbursementRequest(
                        new BigDecimal("100"), LocalDate.of(2026, 12, 20),
                        "BankTransfer", "UTR-ADMIN", null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only Finance");

        // Finance disburses in two parts.
        use("fin", WorkspaceRole.FINANCE);
        AdvanceDtos.EventDetail first = service.addDisbursement(created.id(),
                new AdvanceDtos.DisbursementRequest(
                        new BigDecimal("5000"), LocalDate.of(2026, 12, 20),
                        "BankTransfer", "UTR1", null, "first part"));
        assertThat(first.status()).isEqualTo("PartlyDisbursed");
        assertThat(first.totalDisbursed()).isEqualByComparingTo("5000");
        assertThat(first.disbursements()).hasSize(1);

        assertThatThrownBy(() -> service.addDisbursement(created.id(),
                new AdvanceDtos.DisbursementRequest(
                        new BigDecimal("5000"), LocalDate.of(2026, 12, 20),
                        "BankTransfer", "UTR2", null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("remaining approved advance");

        AdvanceDtos.EventDetail second = service.addDisbursement(created.id(),
                new AdvanceDtos.DisbursementRequest(
                        new BigDecimal("4000"), LocalDate.of(2026, 12, 21),
                        "BankTransfer", "UTR2", null, "final part"));
        assertThat(second.status()).isEqualTo("Disbursed");
        assertThat(second.totalDisbursed()).isEqualByComparingTo("9000");
        assertThat(second.can().disburse()).isFalse();

        // Owner records a vendor payment with bill file and tagged activity.
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        AdvanceDtos.EventDetail paid = service.addVendorPayment(created.id(),
                new AdvanceDtos.VendorPaymentRequest(
                        null, "Sharma Tent House", "9999999999", null,
                        new BigDecimal("6000"), LocalDate.of(2026, 12, 22),
                        "UPI", "UPI-REF", "INV-1", LocalDate.of(2026, 12, 22),
                        true, "Tent and chairs", List.of("act-1")),
                List.of(file("bill.png", "image/png")));
        assertThat(paid.totalPaidToVendors()).isEqualByComparingTo("6000");
        assertThat(paid.balance()).isEqualByComparingTo("3000");
        assertThat(paid.vendorPayments()).hasSize(1);
        assertThat(paid.vendorPayments().getFirst().vendorName()).isEqualTo("Sharma Tent House");
        assertThat(paid.vendorPayments().getFirst().files()).hasSize(1);
        assertThat(paid.vendorPayments().getFirst().activities()).hasSize(1);
        assertThat(repository.findAllVendors()).hasSize(1);

        assertThatThrownBy(() -> service.addVendorPayment(created.id(),
                new AdvanceDtos.VendorPaymentRequest(
                        null, "Another Vendor", null, null,
                        new BigDecimal("4000"), LocalDate.of(2026, 12, 22),
                        "UPI", null, "INV-2", LocalDate.of(2026, 12, 22),
                        false, null, List.of("act-1")),
                List.of(file("bill2.png", "image/png"))))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("available balance");

        AdvanceDtos.EventDetail settlement = service.submitSettlement(created.id(),
                new AdvanceDtos.SettlementRequest("All bills uploaded"));
        assertThat(settlement.status()).isEqualTo("SettlementSubmitted");
        assertThat(settlement.settlementSubmittedOn()).isNotNull();
        assertThat(settlement.can().close()).isFalse();

        assertThatThrownBy(() -> service.close(created.id(), new AdvanceDtos.CloseRequest("ok")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Finance");

        use("admin", WorkspaceRole.ADMIN);
        assertThat(service.counts().toReview()).isZero();
        assertThatThrownBy(() -> service.close(created.id(), new AdvanceDtos.CloseRequest("admin")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only Finance");

        use("fin", WorkspaceRole.FINANCE);
        assertThat(service.counts().toReview()).isEqualTo(1);
        AdvanceDtos.EventDetail closed = service.close(created.id(),
                new AdvanceDtos.CloseRequest("Bills verified"));
        assertThat(closed.status()).isEqualTo("Closed");
        assertThat(closed.closedBy()).isEqualTo("fin");
        assertThat(closed.closedByName()).isEqualTo("Finance User");
        assertThat(closed.closedOn()).isNotNull();
        assertThat(closed.actions()).extracting(AdvanceDtos.ActionEntry::action)
                .containsExactly(
                        "Submitted", "Approved", "Disbursed", "Disbursed",
                        "VendorPaymentAdded", "SettlementSubmitted", "Closed");
    }

    @Test
    void projectManagerCanReviewAndApproveButCannotRaiseEvents() {
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        AdvanceDtos.EventDetail created = service.create(
                new AdvanceDtos.UpsertRequest(
                        "Project review event", "L5-1", "Project activity spend",
                        LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 23),
                        new BigDecimal("12000"), true, null),
                List.of(file("approval.png", "image/png")));

        use("pm", WorkspaceRole.PROJECT_MANAGER);
        AdvanceDtos.Counts counts = service.counts();
        assertThat(counts.allEvents()).isEqualTo(1);
        assertThat(counts.pendingMyApproval()).isEqualTo(1);
        assertThat(service.list("pendingApproval", null, null, null, null, null, 1, 25).totalCount())
                .isEqualTo(1);

        AdvanceDtos.EventDetail visible = service.get(created.id());
        assertThat(visible.can().decide()).isTrue();
        assertThat(visible.can().edit()).isFalse();

        assertThatThrownBy(() -> service.create(
                new AdvanceDtos.UpsertRequest(
                        "PM event", "L5-1", "Should be blocked",
                        LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 23),
                        new BigDecimal("100"), false, null),
                List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Only Operations Managers");

        AdvanceDtos.EventDetail approved = service.decide(created.id(),
                new AdvanceDtos.DecisionRequest("approve", new BigDecimal("11000"), "Approved by PM"));
        assertThat(approved.status()).isEqualTo("Approved");
        assertThat(approved.approvedBy()).isEqualTo("pm");
        assertThat(approved.approvedByName()).isEqualTo("Priya Manager");
        assertThat(approved.approvedAmount()).isEqualByComparingTo("11000");
    }

    @Test
    void notificationsFollowWorkflowStagesAndRoles() {
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        AdvanceDtos.EventDetail created = service.create(
                new AdvanceDtos.UpsertRequest(
                        "Notified event", "L5-1", "Stage notifications",
                        LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 23),
                        new BigDecimal("5000"), true, null),
                List.of(file("approval.png", "image/png")));

        // The creator does not notify themselves for their own submission.
        assertThat(service.notifications()).isEmpty();

        // Another Operations Manager receives the pending approval alert.
        use("om2", WorkspaceRole.OPERATIONS_MANAGER);
        assertThat(service.notifications())
                .extracting(AdvanceDtos.Notification::typeLabel, AdvanceDtos.Notification::actionable)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Advance approval required", true));

        // The Project Manager also receives the pending approval alert.
        use("pm", WorkspaceRole.PROJECT_MANAGER);
        assertThat(service.notifications())
                .extracting(AdvanceDtos.Notification::typeLabel, AdvanceDtos.Notification::actionable)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Advance approval required", true));

        // Finance has nothing until approval.
        use("fin", WorkspaceRole.FINANCE);
        assertThat(service.notifications()).isEmpty();

        use("pm", WorkspaceRole.PROJECT_MANAGER);
        service.decide(created.id(), new AdvanceDtos.DecisionRequest("approve", null, "ok"));
        assertThat(service.notifications()).isEmpty();

        // Approval moves the actionable alert to Finance and notifies the requester.
        use("fin", WorkspaceRole.FINANCE);
        assertThat(service.notifications())
                .extracting(AdvanceDtos.Notification::typeLabel, AdvanceDtos.Notification::actionable)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Advance ready to disburse", true));
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        assertThat(service.notifications())
                .extracting(AdvanceDtos.Notification::typeLabel)
                .contains("Advance approved");

        // Disbursement notifies the requester and clears the Finance alert.
        use("fin", WorkspaceRole.FINANCE);
        service.addDisbursement(created.id(), new AdvanceDtos.DisbursementRequest(
                new BigDecimal("5000"), LocalDate.of(2026, 12, 22),
                "BankTransfer", "UTR-N", null, "paid"));
        assertThat(service.notifications()).isEmpty();
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        assertThat(service.notifications())
                .extracting(AdvanceDtos.Notification::typeLabel)
                .contains("Advance approved", "Advance disbursed");

        // Settlement submission alerts Finance; closing notifies the requester.
        service.submitSettlement(created.id(), new AdvanceDtos.SettlementRequest("done"));
        use("fin", WorkspaceRole.FINANCE);
        assertThat(service.notifications())
                .extracting(AdvanceDtos.Notification::typeLabel, AdvanceDtos.Notification::actionable)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Settlement ready for review", true));
        service.close(created.id(), new AdvanceDtos.CloseRequest("verified"));
        assertThat(service.notifications()).isEmpty();
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        assertThat(service.notifications())
                .extracting(AdvanceDtos.Notification::typeLabel)
                .contains("Advance closed");
    }

    @Test
    void draftCanBeEditedAndSentBackThenResubmitted() {
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        AdvanceDtos.EventDetail draft = service.create(
                new AdvanceDtos.UpsertRequest(
                        "Draft event", "L5-1", "Purpose", LocalDate.of(2026, 12, 22),
                        LocalDate.of(2026, 12, 23), new BigDecimal("500"), false, null),
                List.of());
        assertThat(draft.status()).isEqualTo("Draft");
        assertThat(draft.attachments()).isEmpty();

        assertThatThrownBy(() -> service.submit(draft.id()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("approval mail");

        AdvanceDtos.EventDetail submitted = service.update(draft.id(),
                new AdvanceDtos.UpsertRequest(
                        "Draft event updated", "L5-1", "Updated purpose",
                        LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 24),
                        new BigDecimal("1500"), true, List.of()),
                List.of(file("mail.pdf", "application/pdf")));
        assertThat(submitted.status()).isEqualTo("PendingApproval");
        assertThat(submitted.title()).isEqualTo("Draft event updated");
        assertThat(submitted.attachments()).hasSize(1);

        use("pm", WorkspaceRole.PROJECT_MANAGER);
        assertThatThrownBy(() -> service.decide(draft.id(),
                new AdvanceDtos.DecisionRequest("sendback", null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("remark");
        AdvanceDtos.EventDetail sentBack = service.decide(draft.id(),
                new AdvanceDtos.DecisionRequest("sendback", null, "Add correct purpose"));
        assertThat(sentBack.status()).isEqualTo("SentBack");
        assertThat(sentBack.can().decide()).isFalse();

        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        AdvanceDtos.EventDetail resubmitted = service.update(sentBack.id(),
                new AdvanceDtos.UpsertRequest(
                        "Draft event updated", "L5-1", "Corrected purpose",
                        LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 24),
                        new BigDecimal("1500"), true, null),
                List.of());
        assertThat(resubmitted.status()).isEqualTo("PendingApproval");

        use("pm", WorkspaceRole.PROJECT_MANAGER);
        AdvanceDtos.EventDetail rejected = service.decide(resubmitted.id(),
                new AdvanceDtos.DecisionRequest("reject", null, "Not required"));
        assertThat(rejected.status()).isEqualTo("Rejected");
    }

    @Test
    void visibilityAndCountsAreScopedByRole() {
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        service.create(new AdvanceDtos.UpsertRequest(
                "Event one", "L5-1", "Purpose", LocalDate.of(2026, 12, 22),
                LocalDate.of(2026, 12, 23), new BigDecimal("100"), true, null),
                List.of(file("a.png", "image/png")));

        use("om2", WorkspaceRole.OPERATIONS_MANAGER);
        service.create(new AdvanceDtos.UpsertRequest(
                "Event two", "L5-1", "Purpose", LocalDate.of(2026, 12, 22),
                LocalDate.of(2026, 12, 23), new BigDecimal("200"), true, null),
                List.of(file("b.png", "image/png")));

        use("om2", WorkspaceRole.OPERATIONS_MANAGER);
        AdvanceDtos.Counts managerCounts = service.counts();
        assertThat(managerCounts.myEvents()).isEqualTo(1);
        assertThat(managerCounts.allEvents()).isEqualTo(2);
        assertThat(managerCounts.pendingMyApproval()).isEqualTo(1);
        assertThat(service.list("pendingApproval", null, null, null, null, null, 1, 25).totalCount())
                .isEqualTo(1);

        use("pm", WorkspaceRole.PROJECT_MANAGER);
        AdvanceDtos.Counts pmCounts = service.counts();
        assertThat(pmCounts.allEvents()).isEqualTo(2);
        assertThat(pmCounts.pendingMyApproval()).isEqualTo(2);
        assertThat(pmCounts.myEvents()).isZero();
        assertThat(service.list("pendingApproval", null, null, null, null, null, 1, 25).totalCount())
                .isEqualTo(2);

        use("admin", WorkspaceRole.ADMIN);
        AdvanceDtos.Counts adminCounts = service.counts();
        assertThat(adminCounts.allEvents()).isEqualTo(2);
        assertThat(adminCounts.pendingMyApproval()).isZero();
        assertThat(adminCounts.toDisburse()).isZero();
        assertThat(adminCounts.toReview()).isZero();
    }

    @Test
    void vendorDropdownIncludesMasterVendorsAndMasterVendorCanReceivePayment() {
        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        repository.addMasterVendor(new VendorRecord(
                "312", "SHREE GANESH CATERERS", "9876543210", "27AAPFU0939F1ZV", true));
        repository.addMasterVendor(new VendorRecord(
                "313", "Inactive Master Vendor", null, null, false));
        repository.addAdvanceVendor(new VendorRecord(
                "av-1", "SHREE GANESH CATERERS", "1111111111", null, true));
        repository.addAdvanceVendor(new VendorRecord(
                "av-2", "Legacy Advance Vendor", "9999999999", null, true));

        assertThat(service.vendors(null))
                .extracting(AdvanceDtos.VendorOption::name)
                .containsExactly("Legacy Advance Vendor", "SHREE GANESH CATERERS");
        assertThat(service.vendors("ganesh"))
                .extracting(AdvanceDtos.VendorOption::id, AdvanceDtos.VendorOption::name,
                        AdvanceDtos.VendorOption::mobile, AdvanceDtos.VendorOption::gstin)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(
                        "312", "SHREE GANESH CATERERS", "9876543210", "27AAPFU0939F1ZV"));

        AdvanceDtos.EventDetail created = service.create(
                new AdvanceDtos.UpsertRequest(
                        "Master vendor payment", "L5-1", "Activity spend",
                        LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 24),
                        new BigDecimal("10000"), true, null),
                List.of(file("approval.png", "image/png")));
        use("pm", WorkspaceRole.PROJECT_MANAGER);
        service.decide(created.id(), new AdvanceDtos.DecisionRequest("approve", new BigDecimal("9000"), "ok"));
        use("fin", WorkspaceRole.FINANCE);
        service.addDisbursement(created.id(), new AdvanceDtos.DisbursementRequest(
                new BigDecimal("9000"), LocalDate.of(2026, 12, 21),
                "BankTransfer", "UTR-1", null, "paid"));

        use("om", WorkspaceRole.OPERATIONS_MANAGER);
        AdvanceDtos.EventDetail paid = service.addVendorPayment(created.id(),
                new AdvanceDtos.VendorPaymentRequest(
                        "312", "Ignored name", null, null,
                        new BigDecimal("6000"), LocalDate.of(2026, 12, 22),
                        "UPI", "UPI-1", "INV-1", LocalDate.of(2026, 12, 22),
                        false, null, List.of("act-1")),
                List.of(file("bill.png", "image/png")));

        assertThat(paid.vendorPayments()).hasSize(1);
        assertThat(paid.vendorPayments().getFirst().vendorId()).isEqualTo("312");
        assertThat(paid.vendorPayments().getFirst().vendorName()).isEqualTo("SHREE GANESH CATERERS");
        assertThat(paid.vendorPayments().getFirst().vendorMobile()).isEqualTo("9876543210");
        assertThat(paid.vendorPayments().getFirst().vendorGstin()).isEqualTo("27AAPFU0939F1ZV");
        // Selecting the master vendor must not insert a duplicate into AdvanceVendors.
        assertThat(repository.findAllVendors()).hasSize(2);
    }

    private static final class InMemoryAdvanceRepository extends AdvanceRepository {
        private final Map<String, EventRecord> events = new LinkedHashMap<>();
        private final Map<String, FileDataRecord> files = new LinkedHashMap<>();
        private final Map<String, List<ActionRecord>> actions = new LinkedHashMap<>();
        private final Map<String, List<DisbursementRecord>> disbursements = new LinkedHashMap<>();
        private final Map<String, List<VendorPaymentRecord>> payments = new LinkedHashMap<>();
        private final Map<String, List<PaymentActivityRecord>> paymentActivities = new LinkedHashMap<>();
        private final Map<String, VendorRecord> vendors = new LinkedHashMap<>();
        private final Map<String, VendorRecord> masterVendors = new LinkedHashMap<>();
        private final Map<String, String> names = Map.of(
                "u1", "Asha", "u2", "Ravi", "om", "Maya Manager", "om2", "Second OM",
                "pm", "Priya Manager", "fin", "Finance User", "admin", "Admin I");

        InMemoryAdvanceRepository() {
            super(null);
        }

        @Override public List<EventRecord> findAllEvents() {
            return events.values().stream()
                    .sorted(Comparator.comparing(EventRecord::createdOn,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .toList();
        }

        @Override public EventRecord findEventById(String id) { return events.get(id); }

        @Override public void insertEvent(EventRecord e) { events.put(e.id(), e); }

        @Override public void updateEvent(EventRecord e) { events.put(e.id(), e); }

        @Override public void deleteEvent(String id) {
            events.remove(id);
            for (String fileId : new ArrayList<>(files.keySet())) {
                if (id.equals(metaEventIds.get(fileId))) {
                    files.remove(fileId);
                    metaEventIds.remove(fileId);
                }
            }
            actions.remove(id);
            disbursements.remove(id);
            payments.remove(id);
            paymentActivities.remove(id);
        }

        @Override public List<FileMetaRecord> findApprovalFiles(String eventId) {
            return files.values().stream()
                    .map(FileDataRecord::meta)
                    .filter(f -> "APPROVAL".equals(f.kind()) && eventId.equals(metaEventIds.get(f.id())))
                    .sorted(Comparator.comparing(FileMetaRecord::uploadedOn))
                    .toList();
        }

        private final Map<String, String> metaEventIds = new LinkedHashMap<>();
        private final Map<String, String> metaPaymentIds = new LinkedHashMap<>();

        @Override public List<FileMetaRecord> findBillFiles(String eventId) {
            return files.values().stream()
                    .map(FileDataRecord::meta)
                    .filter(f -> "BILL".equals(f.kind()) && eventId.equals(metaEventIds.get(f.id())))
                    .sorted(Comparator.comparing(FileMetaRecord::uploadedOn))
                    .toList();
        }

        @Override public FileDataRecord findFileById(String eventId, String fileId) {
            if (!eventId.equals(metaEventIds.get(fileId))) return null;
            return files.get(fileId);
        }

        @Override public void insertFile(String id, String eventId, String paymentId, String kind,
                                         String fileName, String contentType, long sizeBytes,
                                         byte[] data, String uploadedBy, LocalDateTime uploadedOn) {
            FileMetaRecord meta = new FileMetaRecord(
                    id, paymentId, kind, fileName, contentType, sizeBytes, uploadedBy, uploadedOn);
            files.put(id, new FileDataRecord(meta, data));
            metaEventIds.put(id, eventId);
            if (paymentId != null) metaPaymentIds.put(id, paymentId);
        }

        @Override public void deleteFileById(String eventId, String fileId) {
            if (eventId.equals(metaEventIds.get(fileId))) {
                files.remove(fileId);
                metaEventIds.remove(fileId);
            }
        }

        @Override public List<ActionRecord> findActions(String eventId) {
            return List.copyOf(actions.getOrDefault(eventId, List.of()));
        }

        @Override public void insertAction(ActionRecord action, String eventId) {
            actions.computeIfAbsent(eventId, ignored -> new ArrayList<>()).add(action);
        }

        @Override public List<DisbursementRecord> findDisbursements(String eventId) {
            return List.copyOf(disbursements.getOrDefault(eventId, List.of()));
        }

        @Override public void insertDisbursement(String eventId, DisbursementRecord d) {
            disbursements.computeIfAbsent(eventId, ignored -> new ArrayList<>()).add(d);
        }

        @Override public List<VendorPaymentRecord> findVendorPayments(String eventId) {
            return List.copyOf(payments.getOrDefault(eventId, List.of()));
        }

        @Override public void insertVendorPayment(String eventId, VendorPaymentRecord p) {
            payments.computeIfAbsent(eventId, ignored -> new ArrayList<>()).add(p);
        }

        @Override public void deleteVendorPaymentCascade(String eventId, String paymentId) {
            payments.computeIfAbsent(eventId, ignored -> new ArrayList<>())
                    .removeIf(p -> p.id().equals(paymentId));
            for (String fileId : new ArrayList<>(files.keySet())) {
                FileMetaRecord meta = files.get(fileId).meta();
                if (paymentId.equals(meta.paymentId()) && eventId.equals(metaEventIds.get(fileId))) {
                    files.remove(fileId);
                    metaEventIds.remove(fileId);
                }
            }
            paymentActivities.computeIfAbsent(eventId, ignored -> new ArrayList<>())
                    .removeIf(a -> a.paymentId().equals(paymentId));
        }

        @Override public List<PaymentActivityRecord> findPaymentActivities(String eventId) {
            return List.copyOf(paymentActivities.getOrDefault(eventId, List.of()));
        }

        @Override public void insertPaymentActivity(String paymentId, String eventId, String activityId,
                                                    LocalDate activityDate, String activityLabel,
                                                    String activityDetail) {
            paymentActivities.computeIfAbsent(eventId, ignored -> new ArrayList<>())
                    .add(new PaymentActivityRecord(paymentId, activityId, activityDate, activityLabel, activityDetail));
        }

        @Override public List<VendorRecord> findAllMasterVendors() {
            return masterVendors.values().stream().toList();
        }

        @Override public VendorRecord findMasterVendorById(String id) {
            return masterVendors.get(id);
        }

        void addMasterVendor(VendorRecord vendor) {
            masterVendors.put(vendor.id(), vendor);
        }

        void addAdvanceVendor(VendorRecord vendor) {
            vendors.put(vendor.id(), vendor);
        }

        @Override public List<VendorRecord> findAllVendors() {
            return vendors.values().stream().toList();
        }

        @Override public VendorRecord findVendorById(String id) { return vendors.get(id); }

        @Override public void insertVendor(VendorRecord vendor, String createdBy) {
            vendors.put(vendor.id(), vendor);
        }

        @Override public List<LocationRecord> findLocations() {
            return List.of(new LocationRecord(
                    "L5-1", "FOT One", "Territory One", "Squad One", "Unit One", "INDIA", true));
        }

        @Override public String findDisplayName(String username) {
            return names.get(username == null ? "" : username.toLowerCase());
        }

        @Override public List<ActivityOptionRecord> findActivitiesForEvent(
                String fotName, String territoryName, String squadName, String unitName,
                LocalDate startDate, LocalDate endDate) {
            return List.of(
                    new ActivityOptionRecord("act-1", LocalDate.of(2026, 12, 22),
                            "Farmer meeting", "Village One", "Village One", "u1", "12"),
                    new ActivityOptionRecord("act-2", LocalDate.of(2026, 12, 23),
                            "Demo day", "Village Two", "Village Two", "u1", "8"));
        }
    }
}
