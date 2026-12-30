package com.attendance.management.service;

import com.attendance.management.dto.AdvanceDtos;
import com.attendance.management.repository.AdvanceRepository;
import com.attendance.management.repository.AdvanceRepository.ActionRecord;
import com.attendance.management.repository.AdvanceRepository.ActivityOptionRecord;
import com.attendance.management.repository.AdvanceRepository.DisbursementRecord;
import com.attendance.management.repository.AdvanceRepository.EventRecord;
import com.attendance.management.repository.AdvanceRepository.FileDataRecord;
import com.attendance.management.repository.AdvanceRepository.FileMetaRecord;
import com.attendance.management.repository.AdvanceRepository.LocationRecord;
import com.attendance.management.repository.AdvanceRepository.PaymentActivityRecord;
import com.attendance.management.repository.AdvanceRepository.VendorPaymentRecord;
import com.attendance.management.repository.AdvanceRepository.VendorRecord;
import com.attendance.management.security.WorkspaceAccess;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.security.WorkspaceRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Event Advances workflow service. */
@Service
@Transactional(readOnly = true)
public class AdvanceService {

    private static final Logger log = LoggerFactory.getLogger(AdvanceService.class);
    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Kolkata");
    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_FILES = 5;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999.99");

    public static final String DRAFT = "Draft";
    public static final String PENDING_APPROVAL = "PendingApproval";
    public static final String SENT_BACK = "SentBack";
    public static final String REJECTED = "Rejected";
    public static final String APPROVED = "Approved";
    public static final String PARTLY_DISBURSED = "PartlyDisbursed";
    public static final String DISBURSED = "Disbursed";
    public static final String SETTLEMENT_SUBMITTED = "SettlementSubmitted";
    public static final String CLOSED = "Closed";

    private static final Set<String> ALL_STATUSES = Set.of(
            DRAFT, PENDING_APPROVAL, SENT_BACK, REJECTED, APPROVED,
            PARTLY_DISBURSED, DISBURSED, SETTLEMENT_SUBMITTED, CLOSED);

    private final AdvanceRepository repository;

    public AdvanceService(AdvanceRepository repository) {
        this.repository = repository;
    }

    // ------------------------------------------------------------------ reads

    public AdvanceDtos.Counts counts() {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        String current = username(access);
        List<EventRecord> events = repository.findAllEvents();
        boolean finance = isFinance(access);
        boolean manager = isAdvanceApprover(access);
        long myEvents = 0;
        long pending = 0;
        long toDisburse = 0;
        long toReview = 0;
        long allEvents = 0;
        for (EventRecord event : events) {
            if (!canView(access, event)) {
                continue;
            }
            allEvents++;
            boolean owner = isOwner(event, current);
            if (owner) {
                myEvents++;
            }
            if (manager && PENDING_APPROVAL.equals(event.status()) && !owner) {
                pending++;
            }
            if (finance && (APPROVED.equals(event.status()) || PARTLY_DISBURSED.equals(event.status()))) {
                toDisburse++;
            }
            if (finance && SETTLEMENT_SUBMITTED.equals(event.status())) {
                toReview++;
            }
        }
        return new AdvanceDtos.Counts(myEvents, pending, toDisburse, toReview, allEvents);
    }

    /**
     * Stage-based in-app notifications derived from the current workflow:
     * approvers get pending approvals, Finance gets ready-to-disburse and
     * settlement-review alerts, and requesters get status updates from actions
     * taken by other roles. No extra notification table is required.
     */
    public List<AdvanceDtos.Notification> notifications() {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        String current = username(access);
        boolean finance = isFinance(access);
        boolean approver = isAdvanceApprover(access);
        boolean supervisor = access.role() == WorkspaceRole.SUPERVISOR;
        List<AdvanceDtos.Notification> items = new ArrayList<>();

        for (EventRecord event : repository.findAllEvents()) {
            if (!canView(access, event)) {
                continue;
            }
            boolean owner = isOwner(event, current);
            String creator = blank(event.createdByName()) ? event.createdBy() : event.createdByName();
            String subject = blank(event.title()) ? creator : creator + " - " + event.title();

            if (approver && PENDING_APPROVAL.equals(event.status()) && !owner) {
                LocalDateTime occurred = event.submittedOn() != null
                        ? event.submittedOn() : event.createdOn();
                items.add(new AdvanceDtos.Notification(
                        "approval-" + event.id(), event.id(), event.eventCode(), event.title(),
                        "advance-approval", "Advance approval required", subject,
                        event.eventCode(), dateOf(occurred), sortAtOf(occurred), true));
            }

            if (finance && (APPROVED.equals(event.status()) || PARTLY_DISBURSED.equals(event.status()))) {
                LocalDateTime occurred = event.approvedOn() != null
                        ? event.approvedOn() : event.updatedOn();
                items.add(new AdvanceDtos.Notification(
                        "disburse-" + event.id(), event.id(), event.eventCode(), event.title(),
                        "advance-disburse", "Advance ready to disburse", subject,
                        event.eventCode(), dateOf(occurred), sortAtOf(occurred), true));
            }

            if (finance && SETTLEMENT_SUBMITTED.equals(event.status())) {
                LocalDateTime occurred = event.settlementSubmittedOn() != null
                        ? event.settlementSubmittedOn() : event.updatedOn();
                items.add(new AdvanceDtos.Notification(
                        "settlement-" + event.id(), event.id(), event.eventCode(), event.title(),
                        "advance-settlement", "Settlement ready for review", subject,
                        event.eventCode(), dateOf(occurred), sortAtOf(occurred), true));
            }

            if (supervisor && PENDING_APPROVAL.equals(event.status()) && !owner) {
                LocalDateTime occurred = event.submittedOn() != null
                        ? event.submittedOn() : event.createdOn();
                items.add(new AdvanceDtos.Notification(
                        "new-" + event.id(), event.id(), event.eventCode(), event.title(),
                        "advance-new", "New advance event raised", subject,
                        event.eventCode(), dateOf(occurred), sortAtOf(occurred), false));
            }

            if (owner) {
                for (ActionRecord action : repository.findActions(event.id())) {
                    String typeLabel = requesterUpdateLabel(action.action());
                    if (typeLabel == null) {
                        continue;
                    }
                    String actor = blank(action.byName()) ? action.byUserName() : action.byName();
                    if (actor != null && actor.equalsIgnoreCase(current)) {
                        continue;
                    }
                    String actorSubject = blank(event.title()) ? actor : actor + " - " + event.title();
                    items.add(new AdvanceDtos.Notification(
                            "update-" + event.id() + "-" + action.id(),
                            event.id(), event.eventCode(), event.title(),
                            "advance-update", typeLabel, actorSubject,
                            event.eventCode(), dateOf(action.onDate()),
                            sortAtOf(action.onDate()), false));
                }
            }
        }

        items.sort(Comparator
                .comparing(AdvanceDtos.Notification::sortAt,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AdvanceDtos.Notification::onDate,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AdvanceDtos.Notification::id));
        return items.size() > 25 ? List.copyOf(items.subList(0, 25)) : List.copyOf(items);
    }

    private static LocalDate dateOf(LocalDateTime value) {
        return value == null ? null : value.toLocalDate();
    }

    private static String sortAtOf(LocalDateTime value) {
        return NotificationTime.format(NotificationTime.fromLocalDateTime(value));
    }

    private static String requesterUpdateLabel(String action) {
        if (action == null) {
            return null;
        }
        return switch (action) {
            case "Approved" -> "Advance approved";
            case "SentBack" -> "Advance sent back for changes";
            case "Rejected" -> "Advance rejected";
            case "Disbursed" -> "Advance disbursed";
            case "Closed" -> "Advance closed";
            default -> null;
        };
    }

    public AdvanceDtos.ListPage list(String scope,
                                     List<String> statuses,
                                     String fotId,
                                     LocalDate fromDate,
                                     LocalDate toDate,
                                     String search,
                                     Integer page,
                                     Integer pageSize) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        String current = username(access);
        boolean finance = isFinance(access);
        boolean manager = isAdvanceApprover(access);
        int safePage = page == null || page < 1 ? 1 : page;
        int safePageSize = pageSize == null ? 25 : Math.min(Math.max(pageSize, 1), 100);
        String selectedScope = normalizeScope(scope);
        Set<String> statusFilter = new LinkedHashSet<>();
        if (statuses != null) {
            for (String status : statuses) {
                if (status == null) continue;
                for (String part : status.split(",")) {
                    String value = part.trim();
                    if (!value.isEmpty()) {
                        String match = ALL_STATUSES.stream()
                                .filter(s -> s.equalsIgnoreCase(value))
                                .findFirst().orElse(value);
                        statusFilter.add(match);
                    }
                }
            }
        }
        String needle = search == null ? null : search.trim().toLowerCase(Locale.ROOT);
        if (needle != null && needle.isEmpty()) needle = null;
        String fot = trim(fotId);

        List<EventRecord> filtered = new ArrayList<>();
        for (EventRecord event : repository.findAllEvents()) {
            if (!canView(access, event)) {
                continue;
            }
            boolean owner = isOwner(event, current);
            boolean include;
            switch (selectedScope) {
                case "mine" -> include = owner;
                case "pendingApproval" -> include = manager && PENDING_APPROVAL.equals(event.status()) && !owner;
                case "toDisburse" -> include = finance
                        && (APPROVED.equals(event.status()) || PARTLY_DISBURSED.equals(event.status()));
                case "toReview" -> include = finance && SETTLEMENT_SUBMITTED.equals(event.status());
                default -> include = true;
            }
            if (!include) continue;
            if (!statusFilter.isEmpty() && !statusFilter.contains(event.status())) continue;
            if (fot != null && (event.fotId() == null || !event.fotId().equalsIgnoreCase(fot))) continue;
            if (fromDate != null || toDate != null) {
                LocalDate eventStart = event.startDate();
                LocalDate eventEnd = event.endDate() != null ? event.endDate() : eventStart;
                if (eventStart == null) continue;
                if (toDate != null && eventStart.isAfter(toDate)) continue;
                if (fromDate != null && eventEnd.isBefore(fromDate)) continue;
            }
            if (needle != null && !matchesEventSearch(event, needle)) continue;
            filtered.add(event);
        }
        filtered.sort(Comparator
                .comparing((EventRecord e) -> e.createdOn(),
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(e -> e.id(), Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        long total = filtered.size();
        int from = Math.min((safePage - 1) * safePageSize, filtered.size());
        int to = Math.min(from + safePageSize, filtered.size());
        List<AdvanceDtos.EventSummary> items = filtered.subList(from, to).stream()
                .map(this::toSummary)
                .toList();
        return new AdvanceDtos.ListPage(items, safePage, safePageSize, total);
    }

    public List<AdvanceDtos.LocationOption> locations() {
        Map<String, LocationRecord> unique = new LinkedHashMap<>();
        for (LocationRecord location : repository.findLocations()) {
            if (!location.active() || location.id() == null || blank(location.fotName())) {
                continue;
            }
            unique.putIfAbsent(location.id(), location);
        }
        return unique.values().stream()
                .sorted(Comparator
                        .comparing((LocationRecord l) -> safe(l.unitName()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(l -> safe(l.squadName()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(l -> safe(l.territoryName()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(l -> safe(l.fotName()), String.CASE_INSENSITIVE_ORDER))
                .map(l -> new AdvanceDtos.LocationOption(
                        l.id(), l.fotName(), l.territoryName(), l.squadName(), l.unitName(), l.countryName()))
                .toList();
    }

    public List<AdvanceDtos.VendorOption> vendors(String search) {
        String needle = search == null ? null : search.trim().toLowerCase(Locale.ROOT);
        if (needle != null && needle.isEmpty()) needle = null;
        final String match = needle;

        // Vendors added/edited in Admin -> Vendors are the primary master list.
        // Keep active dbo.AdvanceVendors records for existing Advances payees,
        // skipping names already present in the master to avoid duplicate options.
        Map<String, VendorRecord> merged = new LinkedHashMap<>();
        Set<String> masterNames = new HashSet<>();
        for (VendorRecord vendor : repository.findAllMasterVendors()) {
            if (!vendor.active()) continue;
            merged.put("id:" + safe(vendor.id()), vendor);
            String nameKey = vendor.name() == null ? "" : vendor.name().trim().toLowerCase(Locale.ROOT);
            if (!nameKey.isEmpty()) masterNames.add(nameKey);
        }
        for (VendorRecord vendor : repository.findAllVendors()) {
            if (!vendor.active()) continue;
            String nameKey = vendor.name() == null ? "" : vendor.name().trim().toLowerCase(Locale.ROOT);
            if (!nameKey.isEmpty() && masterNames.contains(nameKey)) continue;
            merged.putIfAbsent("id:" + safe(vendor.id()), vendor);
        }
        return merged.values().stream()
                .filter(v -> match == null
                        || contains(v.name(), match)
                        || contains(v.mobile(), match)
                        || contains(v.gstin(), match))
                .sorted(Comparator
                        .comparing((VendorRecord v) -> safe(v.name()), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(v -> safe(v.id()), String.CASE_INSENSITIVE_ORDER))
                .map(v -> new AdvanceDtos.VendorOption(v.id(), v.name(), v.mobile(), v.gstin()))
                .toList();
    }

    public AdvanceDtos.EventDetail get(String id) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        EventRecord event = requireVisible(access, id);
        return toDetail(access, event);
    }

    public List<AdvanceDtos.ActivityOption> activities(String id, String search) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        EventRecord event = requireVisible(access, id);
        String needle = search == null ? null : search.trim().toLowerCase(Locale.ROOT);
        if (needle != null && needle.isEmpty()) needle = null;
        final String match = needle;
        return repository.findActivitiesForEvent(
                        event.fotName(), event.territoryName(), event.squadName(), event.unitName(),
                        event.startDate(), event.endDate())
                .stream()
                .filter(a -> match == null
                        || contains(a.label(), match)
                        || contains(a.detail(), match)
                        || contains(a.village(), match)
                        || contains(a.officerName(), match))
                .map(a -> new AdvanceDtos.ActivityOption(
                        a.id(), a.date(), a.label(), a.detail(), a.village(), a.officerName(), a.growers()))
                .toList();
    }

    public AdvanceDtos.DownloadFile file(String id, String fileId) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        requireVisible(access, id);
        FileDataRecord file = repository.findFileById(id, fileId);
        if (file == null || file.data() == null) {
            throw notFound("File not found.");
        }
        return new AdvanceDtos.DownloadFile(
                file.meta().fileName(), file.meta().contentType(), file.data());
    }

    // ----------------------------------------------------------------- writes

    @Transactional
    public synchronized AdvanceDtos.EventDetail create(AdvanceDtos.UpsertRequest request,
                                                       List<MultipartFile> files) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!canCreate(access)) {
            throw forbidden("Only Operations Managers can raise an advance event. Finance handles disbursement and closing.");
        }
        ValidatedUpsert valid = validateUpsert(request);
        List<Upload> uploads = validateFiles(files);
        boolean submit = Boolean.TRUE.equals(request.submit());
        if (uploads.size() > MAX_FILES) {
            throw badRequest("You can attach up to 5 approval mail files.");
        }
        if (submit && uploads.isEmpty()) {
            throw badRequest("Add at least one approval mail screenshot (JPG, PNG or PDF).");
        }
        String username = username(access);
        String displayName = displayName(username);
        LocalDateTime now = now();
        String id = newId();
        String code = nextEventCode(valid.startDate().getYear());
        EventDraft draft = EventDraft.blank(id, code);
        draft.title = valid.title();
        draft.purpose = valid.purpose();
        draft.fotId = valid.location().id();
        draft.fotName = valid.location().fotName();
        draft.territoryName = valid.location().territoryName();
        draft.squadName = valid.location().squadName();
        draft.unitName = valid.location().unitName();
        draft.startDate = valid.startDate();
        draft.endDate = valid.endDate();
        draft.requestedAmount = valid.requestedAmount();
        draft.approvedAmount = null;
        draft.totalDisbursed = BigDecimal.ZERO;
        draft.totalPaidToVendors = BigDecimal.ZERO;
        draft.status = submit ? PENDING_APPROVAL : DRAFT;
        draft.createdBy = username;
        draft.createdByName = displayName;
        draft.createdOn = now;
        draft.submittedOn = submit ? now : null;
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.insertEvent(draft.toRecord());
        storeFiles(id, null, "APPROVAL", uploads, username, now);
        repository.insertAction(new ActionRecord(
                newId(), submit ? "Submitted" : "Saved", DRAFT, draft.status,
                username, displayName, now, null), id);
        return toDetail(access, requireEvent(id));
    }

    @Transactional
    public AdvanceDtos.EventDetail update(String id,
                                           AdvanceDtos.UpsertRequest request,
                                           List<MultipartFile> files) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        EventRecord event = requireEvent(id);
        String username = username(access);
        requireOwner(access, event, "Only the Operations Manager who raised this advance can edit it.");
        if (!DRAFT.equals(event.status()) && !SENT_BACK.equals(event.status())) {
            throw badRequest("Only draft or sent-back advance events can be edited.");
        }
        ValidatedUpsert valid = validateUpsert(request);
        List<Upload> uploads = validateFiles(files);
        List<FileMetaRecord> existingFiles = repository.findApprovalFiles(id);
        Set<String> keepIds = request.keepAttachmentIds() == null
                ? null
                : request.keepAttachmentIds().stream()
                        .filter(v -> v != null && !v.isBlank())
                        .collect(Collectors.toCollection(LinkedHashSet::new));
        List<FileMetaRecord> keptFiles = existingFiles.stream()
                .filter(f -> keepIds == null || keepIds.contains(f.id()))
                .toList();
        int keptCount = keptFiles.size();
        if (keptCount + uploads.size() > MAX_FILES) {
            throw badRequest("You can attach up to 5 approval mail files.");
        }
        boolean submit = Boolean.TRUE.equals(request.submit());
        if (submit && keptCount + uploads.size() < 1) {
            throw badRequest("Add at least one approval mail screenshot (JPG, PNG or PDF).");
        }
        for (FileMetaRecord file : existingFiles) {
            if (keepIds != null && !keepIds.contains(file.id())) {
                repository.deleteFileById(id, file.id());
            }
        }
        LocalDateTime now = now();
        String displayName = displayName(username);
        String fromStatus = event.status();
        EventDraft draft = EventDraft.from(event);
        draft.title = valid.title();
        draft.purpose = valid.purpose();
        draft.fotId = valid.location().id();
        draft.fotName = valid.location().fotName();
        draft.territoryName = valid.location().territoryName();
        draft.squadName = valid.location().squadName();
        draft.unitName = valid.location().unitName();
        draft.startDate = valid.startDate();
        draft.endDate = valid.endDate();
        draft.requestedAmount = valid.requestedAmount();
        draft.status = submit ? PENDING_APPROVAL : fromStatus;
        if (submit) {
            draft.submittedOn = now;
            draft.approvedAmount = null;
            draft.approvedOn = null;
            draft.approvedBy = null;
            draft.approvedByName = null;
        }
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.updateEvent(draft.toRecord());
        storeFiles(id, null, "APPROVAL", uploads, username, now);
        repository.insertAction(new ActionRecord(
                newId(), submit ? "Submitted" : "Saved", fromStatus, draft.status,
                username, displayName, now, null), id);
        return toDetail(access, requireEvent(id));
    }

    @Transactional
    public AdvanceDtos.EventDetail submit(String id) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        EventRecord event = requireEvent(id);
        String username = username(access);
        requireOwner(access, event, "Only the Operations Manager who raised this advance can submit it.");
        if (!DRAFT.equals(event.status()) && !SENT_BACK.equals(event.status())) {
            throw badRequest("Only draft or sent-back advance events can be submitted.");
        }
        List<FileMetaRecord> approvalFiles = repository.findApprovalFiles(id);
        if (approvalFiles.isEmpty()) {
            throw badRequest("Add at least one approval mail screenshot (JPG, PNG or PDF).");
        }
        validateCompleteEvent(event);
        LocalDateTime now = now();
        String fromStatus = event.status();
        EventDraft draft = EventDraft.from(event);
        draft.status = PENDING_APPROVAL;
        draft.submittedOn = now;
        draft.approvedAmount = null;
        draft.approvedOn = null;
        draft.approvedBy = null;
        draft.approvedByName = null;
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.updateEvent(draft.toRecord());
        repository.insertAction(new ActionRecord(
                newId(), "Submitted", fromStatus, PENDING_APPROVAL,
                username, displayName(username), now, null), id);
        return toDetail(access, requireEvent(id));
    }

    @Transactional
    public void delete(String id) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        EventRecord event = requireEvent(id);
        requireOwner(access, event, "Only the Operations Manager who raised this advance can delete it.");
        if (!DRAFT.equals(event.status())) {
            throw badRequest("Only draft advance events can be deleted.");
        }
        repository.deleteEvent(id);
    }

    @Transactional
    public AdvanceDtos.EventDetail decide(String id, AdvanceDtos.DecisionRequest request) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!isAdvanceApprover(access)) {
            throw forbidden("Only a Project Manager or Operations Manager can approve, send back or reject an advance event.");
        }
        EventRecord event = requireEvent(id);
        if (!canView(access, event)) {
            throw forbidden("You do not have access to this advance event.");
        }
        String username = username(access);
        if (isOwner(event, username)) {
            throw forbidden("You cannot decide on an advance request you raised yourself.");
        }
        if (!PENDING_APPROVAL.equals(event.status())) {
            throw badRequest("Only events waiting for approval can be decided.");
        }
        String decision = request == null || request.decision() == null
                ? "" : request.decision().trim().toLowerCase(Locale.ROOT);
        String remarks = request == null ? null : trimToNull(request.remarks());
        if (remarks != null && remarks.length() > 1000) {
            throw badRequest("Remarks must be 1000 characters or less.");
        }
        LocalDateTime now = now();
        String displayName = displayName(username);
        EventDraft draft = EventDraft.from(event);
        String fromStatus = event.status();
        String action;
        String toStatus;
        String actionRemarks = remarks;
        switch (decision) {
            case "approve", "approved" -> {
                BigDecimal requested = event.requestedAmount();
                if (requested == null || requested.signum() <= 0) {
                    throw badRequest("This event has no valid requested amount.");
                }
                BigDecimal approved = request.approvedAmount() == null
                        ? requested : normalizeMoney(request.approvedAmount(), "Approved amount");
                if (approved.compareTo(requested) > 0) {
                    throw badRequest("Approved amount cannot be more than the requested amount.");
                }
                draft.status = APPROVED;
                draft.approvedAmount = approved;
                draft.approvedOn = now;
                draft.approvedBy = username;
                draft.approvedByName = displayName;
                action = "Approved";
                toStatus = APPROVED;
                if (actionRemarks == null) {
                    actionRemarks = "Approved amount " + approved.toPlainString();
                }
            }
            case "sendback", "send_back", "sent_back", "return" -> {
                if (remarks == null) {
                    throw badRequest("Add a remark explaining what needs to change.");
                }
                draft.status = SENT_BACK;
                action = "SentBack";
                toStatus = SENT_BACK;
            }
            case "reject", "rejected" -> {
                if (remarks == null) {
                    throw badRequest("Add a remark explaining why this request is rejected.");
                }
                draft.status = REJECTED;
                action = "Rejected";
                toStatus = REJECTED;
            }
            default -> throw badRequest("Decision must be approve, sendback or reject.");
        }
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.updateEvent(draft.toRecord());
        repository.insertAction(new ActionRecord(
                newId(), action, fromStatus, toStatus, username, displayName, now, actionRemarks), id);
        return toDetail(access, requireEvent(id));
    }

    @Transactional
    public AdvanceDtos.EventDetail addDisbursement(String id, AdvanceDtos.DisbursementRequest request) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!isFinance(access)) {
            throw forbidden("Only Finance can disburse an approved advance.");
        }
        EventRecord event = requireEvent(id);
        if (isOwner(event, username(access))) {
            throw forbidden("Finance cannot disburse an advance raised by the same account.");
        }
        if (!APPROVED.equals(event.status()) && !PARTLY_DISBURSED.equals(event.status())) {
            throw badRequest("Only approved or partly disbursed events can receive a disbursement.");
        }
        if (request == null) {
            throw badRequest("Disbursement details are required.");
        }
        BigDecimal amount = normalizeMoney(request.amount(), "Disbursement amount");
        BigDecimal approvedAmount = nonNull(event.approvedAmount() != null
                ? event.approvedAmount() : event.requestedAmount());
        BigDecimal alreadyDisbursed = nonNull(event.totalDisbursed());
        BigDecimal outstanding = approvedAmount.subtract(alreadyDisbursed);
        if (outstanding.signum() <= 0) {
            throw badRequest("This advance is already fully disbursed.");
        }
        if (amount.compareTo(outstanding) > 0) {
            throw badRequest("Disbursement amount cannot exceed the remaining approved advance of "
                    + outstanding.toPlainString() + ".");
        }
        LocalDate disbursedOn = request.disbursedOn() != null ? request.disbursedOn() : LocalDate.now(DISPLAY_ZONE);
        String paymentMode = requiredText(request.paymentMode(), "Payment mode", 40);
        String reference = optionalText(request.referenceNo(), "Reference number", 120);
        String remarks = optionalText(request.remarks(), "Remarks", 500);
        String receivedBy = normalizeUsername(event.createdBy());
        String receivedByName = blank(event.createdByName()) ? displayName(receivedBy) : event.createdByName();
        if (!blank(request.receivedBy())) {
            String requestedReceiver = normalizeUsername(request.receivedBy());
            if (!requestedReceiver.equals(receivedBy)) {
                String requestedName = repository.findDisplayName(requestedReceiver);
                if (blank(requestedName)) {
                    throw badRequest("Receiving employee was not found.");
                }
                receivedBy = requestedReceiver;
                receivedByName = requestedName;
            }
        }
        String username = username(access);
        String displayName = displayName(username);
        LocalDateTime now = now();
        String disbursementId = newId();
        repository.insertDisbursement(id, new DisbursementRecord(
                disbursementId, amount, disbursedOn, paymentMode, reference,
                receivedBy, receivedByName, remarks, username, displayName, now));
        BigDecimal total = alreadyDisbursed.add(amount);
        String fromStatus = event.status();
        String toStatus = total.compareTo(approvedAmount) >= 0 ? DISBURSED : PARTLY_DISBURSED;
        EventDraft draft = EventDraft.from(event);
        draft.totalDisbursed = total;
        draft.status = toStatus;
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.updateEvent(draft.toRecord());
        repository.insertAction(new ActionRecord(
                newId(), "Disbursed", fromStatus, toStatus, username, displayName, now,
                amount.toPlainString() + " disbursed to " + receivedByName
                        + (remarks == null ? "" : " — " + remarks)), id);
        return toDetail(access, requireEvent(id));
    }

    @Transactional
    public AdvanceDtos.EventDetail addVendorPayment(String id,
                                                    AdvanceDtos.VendorPaymentRequest request,
                                                    List<MultipartFile> files) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        EventRecord event = requireEvent(id);
        String username = username(access);
        requireOwner(access, event, "Only the Operations Manager who raised this advance can record vendor payments.");
        if (!DISBURSED.equals(event.status())) {
            throw badRequest("Vendor payments can be recorded only after the advance is fully disbursed.");
        }
        if (request == null) {
            throw badRequest("Vendor payment details are required.");
        }
        BigDecimal amount = normalizeMoney(request.amount(), "Payment amount");
        BigDecimal outstanding = nonNull(event.totalDisbursed()).subtract(nonNull(event.totalPaidToVendors()));
        if (outstanding.signum() <= 0) {
            throw badRequest("This advance has no remaining balance for vendor payments.");
        }
        if (amount.compareTo(outstanding) > 0) {
            throw badRequest("Payment amount cannot exceed the available balance of "
                    + outstanding.toPlainString() + ".");
        }
        LocalDate paymentDate = request.paymentDate() != null ? request.paymentDate() : LocalDate.now(DISPLAY_ZONE);
        String paymentMode = requiredText(request.paymentMode(), "Payment mode", 40);
        String reference = optionalText(request.referenceNo(), "Reference number", 120);
        String billNumber = requiredText(request.billNumber(), "Bill number", 120);
        if (request.billDate() == null) {
            throw badRequest("Bill date is required.");
        }
        LocalDate billDate = request.billDate();
        String remarks = optionalText(request.remarks(), "Remarks", 500);
        boolean gstIncluded = Boolean.TRUE.equals(request.gstIncluded());

        List<Upload> uploads = validateFiles(files);
        if (uploads.isEmpty()) {
            throw badRequest("Add at least one bill file (JPG, PNG or PDF).");
        }
        if (uploads.size() > MAX_FILES) {
            throw badRequest("You can attach up to 5 bill files.");
        }

        Set<String> selectedActivityIds = new LinkedHashSet<>();
        if (request.taggedActivityIds() != null) {
            for (String value : request.taggedActivityIds()) {
                if (value != null && !value.isBlank()) {
                    selectedActivityIds.add(value.trim());
                }
            }
        }
        if (selectedActivityIds.isEmpty()) {
            throw badRequest("Tag at least one activity for this vendor payment.");
        }
        Map<String, ActivityOptionRecord> allowedActivities = new HashMap<>();
        for (ActivityOptionRecord option : repository.findActivitiesForEvent(
                event.fotName(), event.territoryName(), event.squadName(), event.unitName(),
                event.startDate(), event.endDate())) {
            allowedActivities.put(option.id(), option);
        }
        for (String activityId : selectedActivityIds) {
            if (!allowedActivities.containsKey(activityId)) {
                throw badRequest("A tagged activity is not part of this event's FOT/date range.");
            }
        }

        VendorResolution vendor = resolveVendor(request, username);
        String paymentId = newId();
        String displayName = displayName(username);
        LocalDateTime now = now();
        repository.insertVendorPayment(id, new VendorPaymentRecord(
                paymentId, vendor.id(), vendor.name(), vendor.mobile(), vendor.gstin(),
                amount, paymentDate, paymentMode, reference, billNumber, billDate,
                gstIncluded, remarks, username, displayName, now));
        storeFiles(id, paymentId, "BILL", uploads, username, now);
        for (String activityId : selectedActivityIds) {
            ActivityOptionRecord option = allowedActivities.get(activityId);
            repository.insertPaymentActivity(
                    paymentId, id, activityId, option.date(),
                    firstNonBlank(option.label(), "Field activity"),
                    option.detail());
        }
        BigDecimal totalPaid = nonNull(event.totalPaidToVendors()).add(amount);
        EventDraft draft = EventDraft.from(event);
        draft.totalPaidToVendors = totalPaid;
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.updateEvent(draft.toRecord());
        repository.insertAction(new ActionRecord(
                newId(), "VendorPaymentAdded", DISBURSED, DISBURSED, username, displayName, now,
                "Bill " + billNumber + " — " + vendor.name() + " — " + amount.toPlainString()), id);
        return toDetail(access, requireEvent(id));
    }

    @Transactional
    public AdvanceDtos.EventDetail deleteVendorPayment(String id, String paymentId) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        EventRecord event = requireEvent(id);
        requireOwner(access, event, "Only the Operations Manager who raised this advance can remove a vendor payment.");
        if (!DISBURSED.equals(event.status())) {
            throw badRequest("Vendor payments can be changed only while the event is awaiting settlement.");
        }
        List<VendorPaymentRecord> payments = repository.findVendorPayments(id);
        VendorPaymentRecord target = payments.stream()
                .filter(p -> p.id().equals(paymentId))
                .findFirst()
                .orElseThrow(() -> notFound("Vendor payment not found."));
        String username = username(access);
        LocalDateTime now = now();
        repository.deleteVendorPaymentCascade(id, paymentId);
        BigDecimal totalPaid = payments.stream()
                .filter(p -> !p.id().equals(paymentId))
                .map(p -> nonNull(p.amount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        EventDraft draft = EventDraft.from(event);
        draft.totalPaidToVendors = totalPaid;
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.updateEvent(draft.toRecord());
        repository.insertAction(new ActionRecord(
                newId(), "VendorPaymentRemoved", DISBURSED, DISBURSED, username, displayName(username), now,
                "Removed bill " + target.billNumber() + " — " + target.vendorName()
                        + " — " + nonNull(target.amount()).toPlainString()), id);
        return toDetail(access, requireEvent(id));
    }

    @Transactional
    public AdvanceDtos.EventDetail submitSettlement(String id, AdvanceDtos.SettlementRequest request) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        EventRecord event = requireEvent(id);
        String username = username(access);
        requireOwner(access, event, "Only the Operations Manager who raised this advance can submit its settlement.");
        if (!DISBURSED.equals(event.status())) {
            throw badRequest("Settlement can be submitted only after the advance is fully disbursed.");
        }
        String remarks = request == null ? null : optionalText(request.remarks(), "Settlement remarks", 1000);
        LocalDateTime now = now();
        EventDraft draft = EventDraft.from(event);
        draft.status = SETTLEMENT_SUBMITTED;
        draft.settlementSubmittedOn = now;
        draft.settlementRemarks = remarks;
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.updateEvent(draft.toRecord());
        repository.insertAction(new ActionRecord(
                newId(), "SettlementSubmitted", DISBURSED, SETTLEMENT_SUBMITTED,
                username, displayName(username), now, remarks), id);
        return toDetail(access, requireEvent(id));
    }

    @Transactional
    public AdvanceDtos.EventDetail close(String id, AdvanceDtos.CloseRequest request) {
        WorkspaceAccess access = WorkspaceAccessContext.current();
        if (!isFinance(access)) {
            throw forbidden("Only Finance can review and close a settlement.");
        }
        EventRecord event = requireEvent(id);
        if (isOwner(event, username(access))) {
            throw forbidden("Finance cannot close an advance raised by the same account.");
        }
        if (!SETTLEMENT_SUBMITTED.equals(event.status())) {
            throw badRequest("Only submitted settlements can be closed.");
        }
        String remarks = request == null ? null : optionalText(request.remarks(), "Closing remarks", 1000);
        String username = username(access);
        LocalDateTime now = now();
        EventDraft draft = EventDraft.from(event);
        draft.status = CLOSED;
        draft.closedOn = now;
        draft.closedBy = username;
        draft.closedByName = displayName(username);
        draft.updatedOn = now;
        draft.updatedBy = username;
        repository.updateEvent(draft.toRecord());
        repository.insertAction(new ActionRecord(
                newId(), "Closed", SETTLEMENT_SUBMITTED, CLOSED,
                username, displayName(username), now, remarks), id);
        return toDetail(access, requireEvent(id));
    }

    // -------------------------------------------------------------- validation

    private ValidatedUpsert validateUpsert(AdvanceDtos.UpsertRequest request) {
        if (request == null) {
            throw badRequest("Event details are required.");
        }
        String title = requiredText(request.title(), "Event title", 200);
        String fotId = requiredText(request.fotId(), "FOT", 120);
        AdvanceDtos.LocationOption location = locations().stream()
                .filter(l -> l.id().equalsIgnoreCase(fotId))
                .findFirst()
                .orElse(null);
        if (location == null) {
            throw badRequest("Select a valid FOT.");
        }
        String purpose = requiredText(request.purpose(), "Purpose", 1000);
        if (request.startDate() == null) {
            throw badRequest("Start date is required.");
        }
        if (request.endDate() == null) {
            throw badRequest("End date is required.");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw badRequest("End date cannot be before the start date.");
        }
        BigDecimal amount = normalizeMoney(request.requestedAmount(), "Requested advance");
        return new ValidatedUpsert(title, purpose, location, request.startDate(), request.endDate(), amount);
    }

    private void validateCompleteEvent(EventRecord event) {
        requiredText(event.title(), "Event title", 200);
        requiredText(event.fotId(), "FOT", 120);
        requiredText(event.purpose(), "Purpose", 1000);
        if (event.startDate() == null || event.endDate() == null) {
            throw badRequest("Start date and end date are required.");
        }
        if (event.endDate().isBefore(event.startDate())) {
            throw badRequest("End date cannot be before the start date.");
        }
        normalizeMoney(event.requestedAmount(), "Requested advance");
    }

    private List<Upload> validateFiles(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }
        List<Upload> uploads = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            if (file.getSize() > MAX_FILE_BYTES) {
                throw badRequest("Each file must be 5 MB or smaller.");
            }
            String originalName = sanitizeFileName(file.getOriginalFilename());
            String contentType = resolveContentType(file.getContentType(), originalName);
            if (contentType == null) {
                throw badRequest("Only JPG, PNG or PDF files are allowed.");
            }
            try {
                byte[] bytes = file.getBytes();
                if (bytes.length == 0) {
                    throw badRequest("Uploaded files cannot be empty.");
                }
                if (bytes.length > MAX_FILE_BYTES) {
                    throw badRequest("Each file must be 5 MB or smaller.");
                }
                uploads.add(new Upload(originalName, contentType, bytes));
            } catch (IOException ex) {
                throw badRequest("Could not read an uploaded file.");
            }
        }
        return uploads;
    }

    private void storeFiles(String eventId,
                            String paymentId,
                            String kind,
                            List<Upload> uploads,
                            String username,
                            LocalDateTime now) {
        for (Upload upload : uploads) {
            repository.insertFile(
                    newId(), eventId, paymentId, kind, upload.fileName(), upload.contentType(),
                    upload.bytes().length, upload.bytes(), username, now);
        }
    }

    private String resolveContentType(String rawType, String fileName) {
        String type = rawType == null ? "" : rawType.trim().toLowerCase(Locale.ROOT);
        if (type.equals("image/jpeg") || type.equals("image/jpg") || type.equals("image/pjpeg")) {
            return "image/jpeg";
        }
        if (type.equals("image/png")) {
            return "image/png";
        }
        if (type.equals("application/pdf")) {
            return "application/pdf";
        }
        String lowerName = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);
        if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lowerName.endsWith(".png")) {
            return "image/png";
        }
        if (lowerName.endsWith(".pdf")) {
            return "application/pdf";
        }
        return null;
    }

    private static String sanitizeFileName(String value) {
        String name = value == null ? "attachment" : value.trim();
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0 && slash + 1 < name.length()) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\r\\n\\t]", " ").trim();
        if (name.isEmpty()) {
            name = "attachment";
        }
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    private VendorResolution resolveVendor(AdvanceDtos.VendorPaymentRequest request, String username) {
        String vendorId = trimToNull(request.vendorId());
        if (vendorId != null) {
            VendorRecord vendor = repository.findVendorById(vendorId);
            if (vendor == null) {
                vendor = repository.findMasterVendorById(vendorId);
            }
            if (vendor == null || !vendor.active()) {
                throw badRequest("Selected vendor was not found.");
            }
            String mobile = blank(request.vendorMobile()) ? vendor.mobile() : trimToNull(request.vendorMobile());
            String gstin = blank(request.vendorGstin()) ? vendor.gstin() : trimToNull(request.vendorGstin());
            return new VendorResolution(vendor.id(), vendor.name(), mobile, gstin);
        }
        String name = requiredText(request.vendorName(), "Vendor name", 200);
        String mobile = optionalText(request.vendorMobile(), "Vendor mobile", 30);
        String gstin = optionalText(request.vendorGstin(), "Vendor GSTIN", 40);
        VendorRecord existing = repository.findAllMasterVendors().stream()
                .filter(VendorRecord::active)
                .filter(v -> v.name() != null && v.name().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
        if (existing == null) {
            existing = repository.findAllVendors().stream()
                    .filter(VendorRecord::active)
                    .filter(v -> v.name() != null && v.name().equalsIgnoreCase(name))
                    .findFirst()
                    .orElse(null);
        }
        if (existing != null) {
            return new VendorResolution(
                    existing.id(), existing.name(),
                    existing.mobile() != null ? existing.mobile() : mobile,
                    existing.gstin() != null ? existing.gstin() : gstin);
        }
        String id = newId();
        VendorRecord created = new VendorRecord(id, name, mobile, gstin, true);
        repository.insertVendor(created, username);
        return new VendorResolution(created.id(), created.name(), created.mobile(), created.gstin());
    }

    // ----------------------------------------------------------------- mapping

    private AdvanceDtos.EventSummary toSummary(EventRecord event) {
        return new AdvanceDtos.EventSummary(
                event.id(), event.eventCode(), event.title(), event.fotId(), event.fotName(),
                event.territoryName(), event.squadName(), event.unitName(),
                event.startDate(), event.endDate(), event.requestedAmount(), event.approvedAmount(),
                nonNull(event.totalDisbursed()), nonNull(event.totalPaidToVendors()), balance(event),
                event.status(), event.createdBy(), event.createdByName(), event.createdOn());
    }

    private AdvanceDtos.EventDetail toDetail(WorkspaceAccess access, EventRecord event) {
        String id = event.id();
        List<FileMetaRecord> approvalFiles = repository.findApprovalFiles(id);
        List<AdvanceDtos.FileMeta> attachments = approvalFiles.stream()
                .map(this::toFileMeta)
                .toList();

        List<AdvanceDtos.ActionEntry> actions = repository.findActions(id).stream()
                .map(a -> new AdvanceDtos.ActionEntry(
                        a.id(), a.action(), a.fromStatus(), a.toStatus(),
                        a.byUserName(), a.byName(), a.onDate(), a.remarks()))
                .toList();

        List<AdvanceDtos.DisbursementEntry> disbursements = repository.findDisbursements(id).stream()
                .map(d -> new AdvanceDtos.DisbursementEntry(
                        d.id(), d.amount(), d.disbursedOn(), d.paymentMode(), d.referenceNo(),
                        d.receivedBy(), d.receivedByName(), d.remarks(),
                        d.recordedBy(), d.recordedByName(), d.recordedOn()))
                .toList();

        Map<String, List<AdvanceDtos.FileMeta>> billFilesByPayment = repository.findBillFiles(id).stream()
                .filter(f -> f.paymentId() != null)
                .collect(Collectors.groupingBy(
                        FileMetaRecord::paymentId, LinkedHashMap::new,
                        Collectors.mapping(this::toFileMeta, Collectors.toList())));
        Map<String, List<AdvanceDtos.ActivityTag>> activitiesByPayment = new LinkedHashMap<>();
        for (PaymentActivityRecord a : repository.findPaymentActivities(id)) {
            activitiesByPayment.computeIfAbsent(a.paymentId(), ignored -> new ArrayList<>())
                    .add(new AdvanceDtos.ActivityTag(
                            a.activityId(), a.activityDate(), a.activityLabel(), a.activityDetail()));
        }
        List<AdvanceDtos.VendorPaymentEntry> vendorPayments = repository.findVendorPayments(id).stream()
                .map(p -> new AdvanceDtos.VendorPaymentEntry(
                        p.id(), p.vendorId(), p.vendorName(), p.vendorMobile(), p.vendorGstin(),
                        p.amount(), p.paymentDate(), p.paymentMode(), p.referenceNo(),
                        p.billNumber(), p.billDate(), p.gstIncluded(), p.remarks(),
                        billFilesByPayment.getOrDefault(p.id(), List.of()),
                        activitiesByPayment.getOrDefault(p.id(), List.of()),
                        p.recordedBy(), p.recordedByName(), p.recordedOn()))
                .toList();

        AdvanceDtos.EventPermissions can = permissions(access, event);
        return new AdvanceDtos.EventDetail(
                event.id(), event.eventCode(), event.title(), event.purpose(),
                event.fotId(), event.fotName(), event.territoryName(), event.squadName(), event.unitName(),
                event.startDate(), event.endDate(), event.requestedAmount(), event.approvedAmount(),
                nonNull(event.totalDisbursed()), nonNull(event.totalPaidToVendors()), balance(event),
                event.status(), event.createdBy(), event.createdByName(), event.createdOn(),
                event.submittedOn(), event.approvedOn(), event.approvedBy(), event.approvedByName(),
                event.settlementSubmittedOn(), event.settlementRemarks(),
                event.closedOn(), event.closedBy(), event.closedByName(),
                attachments, actions, disbursements, vendorPayments, can);
    }

    private AdvanceDtos.FileMeta toFileMeta(FileMetaRecord file) {
        return new AdvanceDtos.FileMeta(
                file.id(), file.kind(), file.fileName(), file.contentType(), file.sizeBytes());
    }

    private AdvanceDtos.EventPermissions permissions(WorkspaceAccess access, EventRecord event) {
        boolean owner = isOwner(event, username(access));
        boolean finance = isFinance(access);
        boolean manager = isAdvanceApprover(access);
        boolean editableDraft = owner && (DRAFT.equals(event.status()) || SENT_BACK.equals(event.status()));
        return new AdvanceDtos.EventPermissions(
                editableDraft,
                owner && DRAFT.equals(event.status()),
                editableDraft,
                manager && PENDING_APPROVAL.equals(event.status()) && !owner,
                finance && (APPROVED.equals(event.status()) || PARTLY_DISBURSED.equals(event.status())),
                owner && DISBURSED.equals(event.status()),
                owner && DISBURSED.equals(event.status()),
                finance && SETTLEMENT_SUBMITTED.equals(event.status()));
    }

    // ----------------------------------------------------------------- helpers

    private EventRecord requireEvent(String id) {
        if (id == null || id.isBlank()) {
            throw notFound("Advance event not found.");
        }
        EventRecord event = repository.findEventById(id.trim());
        if (event == null) {
            throw notFound("Advance event not found.");
        }
        return event;
    }

    private EventRecord requireVisible(WorkspaceAccess access, String id) {
        EventRecord event = requireEvent(id);
        if (!canView(access, event)) {
            throw forbidden("You do not have access to this advance event.");
        }
        return event;
    }

    private void requireOwner(WorkspaceAccess access, EventRecord event, String message) {
        if (!isOwner(event, username(access))) {
            throw forbidden(message);
        }
    }

    private static boolean canView(WorkspaceAccess access, EventRecord event) {
        if (isAdmin(access) || isFinance(access) || isAdvanceApprover(access)) {
            return true;
        }
        // Supervisors get read-only visibility of advances raised by their team.
        if (access.role() == WorkspaceRole.SUPERVISOR && access.canView(event.createdBy())) {
            return true;
        }
        return isOwner(event, username(access));
    }

    private static boolean canCreate(WorkspaceAccess access) {
        // Operations Managers raise events. Project Managers approve them
        // (no self-approval); Finance disburses and closes; Admin is view-only.
        return access.role() == WorkspaceRole.OPERATIONS_MANAGER;
    }

    private static boolean isOwner(EventRecord event, String username) {
        return event.createdBy() != null && event.createdBy().equalsIgnoreCase(username);
    }

    private static String username(WorkspaceAccess access) {
        return normalizeUsername(access.username());
    }

    private static String normalizeUsername(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        return normalized.isEmpty() ? "system" : normalized;
    }

    private static boolean isAdmin(WorkspaceAccess access) {
        return access.role() == WorkspaceRole.ADMIN;
    }

    private static boolean isFinance(WorkspaceAccess access) {
        return access.role().isFinance();
    }

    private static boolean isAdvanceApprover(WorkspaceAccess access) {
        return access.role().isAdvanceApprover();
    }

    private String displayName(String username) {
        String name = repository.findDisplayName(username);
        if (!blank(name)) {
            return name;
        }
        return blank(username) ? "User" : username;
    }

    private String nextEventCode(int year) {
        String prefix = "ADV-" + year + "-";
        int max = 0;
        for (EventRecord event : repository.findAllEvents()) {
            String code = event.eventCode();
            if (code == null || !code.startsWith(prefix)) {
                continue;
            }
            try {
                int value = Integer.parseInt(code.substring(prefix.length()));
                if (value > max) {
                    max = value;
                }
            } catch (NumberFormatException ignored) {
                // Ignore malformed legacy codes.
            }
        }
        return prefix + String.format(Locale.ROOT, "%05d", max + 1);
    }

    private static String normalizeScope(String scope) {
        String value = scope == null ? "all" : scope.trim();
        if (value.equalsIgnoreCase("mine")
                || value.equalsIgnoreCase("all")
                || value.equalsIgnoreCase("pendingApproval")
                || value.equalsIgnoreCase("pending")
                || value.equalsIgnoreCase("toDisburse")
                || value.equalsIgnoreCase("disburse")
                || value.equalsIgnoreCase("toReview")
                || value.equalsIgnoreCase("review")) {
            if (value.equalsIgnoreCase("pending")) return "pendingApproval";
            if (value.equalsIgnoreCase("disburse")) return "toDisburse";
            if (value.equalsIgnoreCase("review")) return "toReview";
            if (value.equalsIgnoreCase("mine")) return "mine";
            if (value.equalsIgnoreCase("pendingApproval")) return "pendingApproval";
            if (value.equalsIgnoreCase("toDisburse")) return "toDisburse";
            if (value.equalsIgnoreCase("toReview")) return "toReview";
            return "all";
        }
        return "all";
    }

    private static boolean matchesEventSearch(EventRecord event, String needle) {
        return contains(event.eventCode(), needle)
                || contains(event.title(), needle)
                || contains(event.fotName(), needle)
                || contains(event.territoryName(), needle)
                || contains(event.squadName(), needle)
                || contains(event.unitName(), needle)
                || contains(event.purpose(), needle)
                || contains(event.createdByName(), needle);
    }

    private static boolean contains(String value, String needleLower) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needleLower);
    }

    private static BigDecimal normalizeMoney(BigDecimal value, String label) {
        if (value == null) {
            throw badRequest(label + " is required.");
        }
        if (value.signum() <= 0) {
            throw badRequest(label + " must be greater than zero.");
        }
        if (value.compareTo(MAX_AMOUNT) > 0) {
            throw badRequest(label + " is too large.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal nonNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal balance(EventRecord event) {
        BigDecimal value = nonNull(event.totalDisbursed()).subtract(nonNull(event.totalPaidToVendors()));
        return value.signum() < 0 ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : value;
    }

    private static String requiredText(String value, String label, int maxLength) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw badRequest(label + " is required.");
        }
        if (trimmed.length() > maxLength) {
            throw badRequest(label + " must be " + maxLength + " characters or less.");
        }
        return trimmed;
    }

    private static String optionalText(String value, String label, int maxLength) {
        String trimmed = trimToNull(value);
        if (trimmed != null && trimmed.length() > maxLength) {
            throw badRequest(label + " must be " + maxLength + " characters or less.");
        }
        return trimmed;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String trim(String value) {
        return trimToNull(value);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            String trimmed = trimToNull(value);
            if (trimmed != null) return trimmed;
        }
        return null;
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(DISPLAY_ZONE).withNano(0);
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException forbidden(String message) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, message);
    }

    private static ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private record ValidatedUpsert(
            String title,
            String purpose,
            AdvanceDtos.LocationOption location,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal requestedAmount) {
    }

    private record Upload(String fileName, String contentType, byte[] bytes) {
    }

    private record VendorResolution(String id, String name, String mobile, String gstin) {
    }

    private static final class EventDraft {
        private String id;
        private String eventCode;
        private String title;
        private String purpose;
        private String fotId;
        private String fotName;
        private String territoryName;
        private String squadName;
        private String unitName;
        private LocalDate startDate;
        private LocalDate endDate;
        private BigDecimal requestedAmount;
        private BigDecimal approvedAmount;
        private BigDecimal totalDisbursed = BigDecimal.ZERO;
        private BigDecimal totalPaidToVendors = BigDecimal.ZERO;
        private String status;
        private String createdBy;
        private String createdByName;
        private LocalDateTime createdOn;
        private LocalDateTime submittedOn;
        private LocalDateTime approvedOn;
        private String approvedBy;
        private String approvedByName;
        private LocalDateTime settlementSubmittedOn;
        private String settlementRemarks;
        private LocalDateTime closedOn;
        private String closedBy;
        private String closedByName;
        private LocalDateTime updatedOn;
        private String updatedBy;

        private EventDraft() {
        }

        private static EventDraft blank(String id, String eventCode) {
            EventDraft draft = new EventDraft();
            draft.id = id;
            draft.eventCode = eventCode;
            return draft;
        }

        private static EventDraft from(EventRecord e) {
            EventDraft d = new EventDraft();
            d.id = e.id();
            d.eventCode = e.eventCode();
            d.title = e.title();
            d.purpose = e.purpose();
            d.fotId = e.fotId();
            d.fotName = e.fotName();
            d.territoryName = e.territoryName();
            d.squadName = e.squadName();
            d.unitName = e.unitName();
            d.startDate = e.startDate();
            d.endDate = e.endDate();
            d.requestedAmount = e.requestedAmount();
            d.approvedAmount = e.approvedAmount();
            d.totalDisbursed = nonNull(e.totalDisbursed());
            d.totalPaidToVendors = nonNull(e.totalPaidToVendors());
            d.status = e.status();
            d.createdBy = e.createdBy();
            d.createdByName = e.createdByName();
            d.createdOn = e.createdOn();
            d.submittedOn = e.submittedOn();
            d.approvedOn = e.approvedOn();
            d.approvedBy = e.approvedBy();
            d.approvedByName = e.approvedByName();
            d.settlementSubmittedOn = e.settlementSubmittedOn();
            d.settlementRemarks = e.settlementRemarks();
            d.closedOn = e.closedOn();
            d.closedBy = e.closedBy();
            d.closedByName = e.closedByName();
            d.updatedOn = e.updatedOn();
            d.updatedBy = e.updatedBy();
            return d;
        }

        private EventRecord toRecord() {
            return new EventRecord(
                    id, eventCode, title, purpose, fotId, fotName, territoryName, squadName,
                    unitName, startDate, endDate, requestedAmount, approvedAmount,
                    nonNull(totalDisbursed), nonNull(totalPaidToVendors), status, createdBy,
                    createdByName, createdOn, submittedOn, approvedOn, approvedBy,
                    approvedByName, settlementSubmittedOn, settlementRemarks, closedOn,
                    closedBy, closedByName, updatedOn, updatedBy);
        }
    }
}
