package com.attendance.management.repository;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * Persistence for the Event Advances workspace.
 *
 * <p>The new dbo.Advance* tables are separate from the legacy read-only
 * dbo.Advances table. The application database login is read-only by default;
 * tools/advances/apply-advances-schema.sql must be run once by a database
 * administrator before this module is used in an environment.</p>
 */
@Repository
public class AdvanceRepository {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String EVENT_COLUMNS = """
            _id, EventCode, Title, Purpose, FotId, FotName, TerritoryName, SquadName, UnitName,
            StartDate, EndDate, RequestedAmount, ApprovedAmount, TotalDisbursed, TotalPaidToVendors,
            Status, CreatedBy, CreatedByName, CreatedOn, SubmittedOn, ApprovedOn, ApprovedBy,
            ApprovedByName, SettlementSubmittedOn, SettlementRemarks, ClosedOn, ClosedBy,
            ClosedByName, UpdatedOn, UpdatedBy
            """;

    private final JdbcTemplate jdbc;

    public AdvanceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ events

    public List<EventRecord> findAllEvents() {
        return jdbc.query(
                "SELECT " + EVENT_COLUMNS + " FROM dbo.AdvanceEvents ORDER BY CreatedOn DESC, _id DESC",
                eventMapper());
    }

    public EventRecord findEventById(String id) {
        List<EventRecord> rows = jdbc.query(
                "SELECT " + EVENT_COLUMNS + " FROM dbo.AdvanceEvents WHERE _id = ?",
                eventMapper(), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertEvent(EventRecord e) {
        jdbc.update("""
                        INSERT INTO dbo.AdvanceEvents (
                            _id, EventCode, Title, Purpose, FotId, FotName, TerritoryName, SquadName,
                            UnitName, StartDate, EndDate, RequestedAmount, ApprovedAmount,
                            TotalDisbursed, TotalPaidToVendors, Status, CreatedBy, CreatedByName,
                            CreatedOn, SubmittedOn, ApprovedOn, ApprovedBy, ApprovedByName,
                            SettlementSubmittedOn, SettlementRemarks, ClosedOn, ClosedBy,
                            ClosedByName, UpdatedOn, UpdatedBy
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                                  ?, ?, ?, ?, ?, ?, ?)
                        """,
                e.id(), e.eventCode(), e.title(), e.purpose(), e.fotId(), e.fotName(),
                e.territoryName(), e.squadName(), e.unitName(), sqlDate(e.startDate()),
                sqlDate(e.endDate()), e.requestedAmount(), e.approvedAmount(), e.totalDisbursed(),
                e.totalPaidToVendors(), e.status(), e.createdBy(), e.createdByName(),
                timestamp(e.createdOn()), timestamp(e.submittedOn()), timestamp(e.approvedOn()),
                e.approvedBy(), e.approvedByName(), timestamp(e.settlementSubmittedOn()),
                e.settlementRemarks(), timestamp(e.closedOn()), e.closedBy(), e.closedByName(),
                timestamp(e.updatedOn()), e.updatedBy());
    }

    public void updateEvent(EventRecord e) {
        jdbc.update("""
                        UPDATE dbo.AdvanceEvents SET
                            Title = ?, Purpose = ?, FotId = ?, FotName = ?, TerritoryName = ?,
                            SquadName = ?, UnitName = ?, StartDate = ?, EndDate = ?,
                            RequestedAmount = ?, ApprovedAmount = ?, TotalDisbursed = ?,
                            TotalPaidToVendors = ?, Status = ?, SubmittedOn = ?, ApprovedOn = ?,
                            ApprovedBy = ?, ApprovedByName = ?, SettlementSubmittedOn = ?,
                            SettlementRemarks = ?, ClosedOn = ?, ClosedBy = ?, ClosedByName = ?,
                            UpdatedOn = ?, UpdatedBy = ?
                        WHERE _id = ?
                        """,
                e.title(), e.purpose(), e.fotId(), e.fotName(), e.territoryName(), e.squadName(),
                e.unitName(), sqlDate(e.startDate()), sqlDate(e.endDate()), e.requestedAmount(),
                e.approvedAmount(), e.totalDisbursed(), e.totalPaidToVendors(), e.status(),
                timestamp(e.submittedOn()), timestamp(e.approvedOn()), e.approvedBy(),
                e.approvedByName(), timestamp(e.settlementSubmittedOn()), e.settlementRemarks(),
                timestamp(e.closedOn()), e.closedBy(), e.closedByName(), timestamp(e.updatedOn()),
                e.updatedBy(), e.id());
    }

    public void deleteEvent(String id) {
        jdbc.update("DELETE FROM dbo.AdvanceEventFiles WHERE EventId = ?", id);
        jdbc.update("DELETE FROM dbo.AdvanceEventActions WHERE EventId = ?", id);
        jdbc.update("DELETE FROM dbo.AdvanceEventDisbursements WHERE EventId = ?", id);
        jdbc.update("DELETE FROM dbo.AdvanceVendorPaymentActivities WHERE EventId = ?", id);
        jdbc.update("DELETE FROM dbo.AdvanceVendorPayments WHERE EventId = ?", id);
        jdbc.update("DELETE FROM dbo.AdvanceEvents WHERE _id = ?", id);
    }

    // ------------------------------------------------------------------ files

    public List<FileMetaRecord> findApprovalFiles(String eventId) {
        return jdbc.query("""
                        SELECT _id, PaymentId, Kind, FileName, ContentType, SizeBytes, UploadedBy, UploadedOn
                        FROM dbo.AdvanceEventFiles
                        WHERE EventId = ? AND Kind = 'APPROVAL'
                        ORDER BY UploadedOn, _id
                        """,
                fileMetaMapper(), eventId);
    }

    public List<FileMetaRecord> findBillFiles(String eventId) {
        return jdbc.query("""
                        SELECT _id, PaymentId, Kind, FileName, ContentType, SizeBytes, UploadedBy, UploadedOn
                        FROM dbo.AdvanceEventFiles
                        WHERE EventId = ? AND Kind = 'BILL'
                        ORDER BY UploadedOn, _id
                        """,
                fileMetaMapper(), eventId);
    }

    public FileDataRecord findFileById(String eventId, String fileId) {
        List<FileDataRecord> rows = jdbc.query("""
                        SELECT _id, PaymentId, Kind, FileName, ContentType, SizeBytes, UploadedBy,
                               UploadedOn, FileData
                        FROM dbo.AdvanceEventFiles
                        WHERE EventId = ? AND _id = ?
                        """,
                (rs, rowNum) -> new FileDataRecord(fileMetaMapper().mapRow(rs, rowNum), rs.getBytes("FileData")),
                eventId, fileId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertFile(String id,
                           String eventId,
                           String paymentId,
                           String kind,
                           String fileName,
                           String contentType,
                           long sizeBytes,
                           byte[] data,
                           String uploadedBy,
                           LocalDateTime uploadedOn) {
        jdbc.update("""
                        INSERT INTO dbo.AdvanceEventFiles (
                            _id, EventId, PaymentId, Kind, FileName, ContentType, SizeBytes,
                            FileData, UploadedBy, UploadedOn
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                id, eventId, paymentId, kind, fileName, contentType, sizeBytes, data,
                uploadedBy, timestamp(uploadedOn));
    }

    public void deleteFileById(String eventId, String fileId) {
        jdbc.update("DELETE FROM dbo.AdvanceEventFiles WHERE EventId = ? AND _id = ?", eventId, fileId);
    }

    // ------------------------------------------------------------------ actions

    public List<ActionRecord> findActions(String eventId) {
        return jdbc.query("""
                        SELECT _id, Action, FromStatus, ToStatus, ByUserName, ByName, OnDate, Remarks
                        FROM dbo.AdvanceEventActions
                        WHERE EventId = ?
                        ORDER BY ActionSeq
                        """,
                (rs, rowNum) -> new ActionRecord(
                        rs.getString("_id"),
                        rs.getString("Action"),
                        rs.getString("FromStatus"),
                        rs.getString("ToStatus"),
                        rs.getString("ByUserName"),
                        rs.getString("ByName"),
                        localDateTime(rs, "OnDate"),
                        rs.getString("Remarks")),
                eventId);
    }

    public void insertAction(ActionRecord action, String eventId) {
        jdbc.update("""
                        INSERT INTO dbo.AdvanceEventActions (
                            _id, EventId, Action, FromStatus, ToStatus, ByUserName, ByName, OnDate, Remarks
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                action.id(), eventId, action.action(), action.fromStatus(), action.toStatus(),
                action.byUserName(), action.byName(), timestamp(action.onDate()), action.remarks());
    }

    // ------------------------------------------------------------ disbursements

    public List<DisbursementRecord> findDisbursements(String eventId) {
        return jdbc.query("""
                        SELECT _id, Amount, DisbursedOn, PaymentMode, ReferenceNo, ReceivedBy,
                               ReceivedByName, Remarks, RecordedBy, RecordedByName, RecordedOn
                        FROM dbo.AdvanceEventDisbursements
                        WHERE EventId = ?
                        ORDER BY RecordedOn, _id
                        """,
                (rs, rowNum) -> new DisbursementRecord(
                        rs.getString("_id"),
                        rs.getBigDecimal("Amount"),
                        localDate(rs, "DisbursedOn"),
                        rs.getString("PaymentMode"),
                        rs.getString("ReferenceNo"),
                        rs.getString("ReceivedBy"),
                        rs.getString("ReceivedByName"),
                        rs.getString("Remarks"),
                        rs.getString("RecordedBy"),
                        rs.getString("RecordedByName"),
                        localDateTime(rs, "RecordedOn")),
                eventId);
    }

    public void insertDisbursement(String eventId, DisbursementRecord d) {
        jdbc.update("""
                        INSERT INTO dbo.AdvanceEventDisbursements (
                            _id, EventId, Amount, DisbursedOn, PaymentMode, ReferenceNo, ReceivedBy,
                            ReceivedByName, Remarks, RecordedBy, RecordedByName, RecordedOn
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                d.id(), eventId, d.amount(), sqlDate(d.disbursedOn()), d.paymentMode(),
                d.referenceNo(), d.receivedBy(), d.receivedByName(), d.remarks(), d.recordedBy(),
                d.recordedByName(), timestamp(d.recordedOn()));
    }

    // ------------------------------------------------------------ vendor payments

    public List<VendorPaymentRecord> findVendorPayments(String eventId) {
        return jdbc.query("""
                        SELECT _id, VendorId, VendorName, VendorMobile, VendorGstin, Amount,
                               PaymentDate, PaymentMode, ReferenceNo, BillNumber, BillDate, GstIncluded,
                               Remarks, RecordedBy, RecordedByName, RecordedOn
                        FROM dbo.AdvanceVendorPayments
                        WHERE EventId = ?
                        ORDER BY RecordedOn, _id
                        """,
                (rs, rowNum) -> new VendorPaymentRecord(
                        rs.getString("_id"),
                        rs.getString("VendorId"),
                        rs.getString("VendorName"),
                        rs.getString("VendorMobile"),
                        rs.getString("VendorGstin"),
                        rs.getBigDecimal("Amount"),
                        localDate(rs, "PaymentDate"),
                        rs.getString("PaymentMode"),
                        rs.getString("ReferenceNo"),
                        rs.getString("BillNumber"),
                        localDate(rs, "BillDate"),
                        rs.getBoolean("GstIncluded"),
                        rs.getString("Remarks"),
                        rs.getString("RecordedBy"),
                        rs.getString("RecordedByName"),
                        localDateTime(rs, "RecordedOn")),
                eventId);
    }

    public void insertVendorPayment(String eventId, VendorPaymentRecord p) {
        jdbc.update("""
                        INSERT INTO dbo.AdvanceVendorPayments (
                            _id, EventId, VendorId, VendorName, VendorMobile, VendorGstin, Amount,
                            PaymentDate, PaymentMode, ReferenceNo, BillNumber, BillDate, GstIncluded,
                            Remarks, RecordedBy, RecordedByName, RecordedOn
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                p.id(), eventId, p.vendorId(), p.vendorName(), p.vendorMobile(), p.vendorGstin(),
                p.amount(), sqlDate(p.paymentDate()), p.paymentMode(), p.referenceNo(),
                p.billNumber(), sqlDate(p.billDate()), p.gstIncluded(), p.remarks(),
                p.recordedBy(), p.recordedByName(), timestamp(p.recordedOn()));
    }

    public void deleteVendorPaymentCascade(String eventId, String paymentId) {
        jdbc.update("DELETE FROM dbo.AdvanceEventFiles WHERE EventId = ? AND PaymentId = ?",
                eventId, paymentId);
        jdbc.update("DELETE FROM dbo.AdvanceVendorPaymentActivities WHERE EventId = ? AND PaymentId = ?",
                eventId, paymentId);
        jdbc.update("DELETE FROM dbo.AdvanceVendorPayments WHERE EventId = ? AND _id = ?",
                eventId, paymentId);
    }

    public List<PaymentActivityRecord> findPaymentActivities(String eventId) {
        return jdbc.query("""
                        SELECT PaymentId, ActivityId, ActivityDate, ActivityLabel, ActivityDetail
                        FROM dbo.AdvanceVendorPaymentActivities
                        WHERE EventId = ?
                        ORDER BY PaymentId, ActivityDate, ActivityId
                        """,
                (rs, rowNum) -> new PaymentActivityRecord(
                        rs.getString("PaymentId"),
                        rs.getString("ActivityId"),
                        localDate(rs, "ActivityDate"),
                        rs.getString("ActivityLabel"),
                        rs.getString("ActivityDetail")),
                eventId);
    }

    public void insertPaymentActivity(String paymentId,
                                      String eventId,
                                      String activityId,
                                      LocalDate activityDate,
                                      String activityLabel,
                                      String activityDetail) {
        jdbc.update("""
                        INSERT INTO dbo.AdvanceVendorPaymentActivities (
                            PaymentId, EventId, ActivityId, ActivityDate, ActivityLabel, ActivityDetail
                        ) VALUES (?, ?, ?, ?, ?, ?)
                        """,
                paymentId, eventId, activityId, sqlDate(activityDate), activityLabel, activityDetail);
    }

    // ------------------------------------------------------------------ vendors

    public List<VendorRecord> findAllVendors() {
        return jdbc.query("""
                        SELECT _id, Name, Mobile, Gstin, IsActive
                        FROM dbo.AdvanceVendors
                        ORDER BY Name, _id
                        """,
                (rs, rowNum) -> new VendorRecord(
                        rs.getString("_id"),
                        rs.getString("Name"),
                        rs.getString("Mobile"),
                        rs.getString("Gstin"),
                        rs.getBoolean("IsActive")));
    }

    public VendorRecord findVendorById(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        List<VendorRecord> rows = jdbc.query("""
                        SELECT _id, Name, Mobile, Gstin, IsActive
                        FROM dbo.AdvanceVendors WHERE _id = ?
                        """,
                (rs, rowNum) -> new VendorRecord(
                        rs.getString("_id"),
                        rs.getString("Name"),
                        rs.getString("Mobile"),
                        rs.getString("Gstin"),
                        rs.getBoolean("IsActive")),
                id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertVendor(VendorRecord vendor, String createdBy) {
        jdbc.update("""
                        INSERT INTO dbo.AdvanceVendors (_id, Name, Mobile, Gstin, CreatedBy, CreatedOn, IsActive)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """,
                vendor.id(), vendor.name(), vendor.mobile(), vendor.gstin(), createdBy,
                timestamp(LocalDateTime.now()), vendor.active());
    }

    /**
     * Active and inactive vendors from the Admin/OM vendor master. Mobile and
     * GSTIN live inside the extended JSON profile; legacy rows simply have no
     * profile and return null for those fields.
     */
    public List<VendorRecord> findAllMasterVendors() {
        return jdbc.query("""
                        SELECT _id, VendorName, IsActive, __mongo_raw
                        FROM dbo.Vendors
                        ORDER BY LOWER(LTRIM(RTRIM(COALESCE(VendorName, '')))), _id
                        """,
                (rs, rowNum) -> masterVendorRecord(rs));
    }

    public VendorRecord findMasterVendorById(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        List<VendorRecord> rows = jdbc.query("""
                        SELECT _id, VendorName, IsActive, __mongo_raw
                        FROM dbo.Vendors
                        WHERE _id = ?
                        """,
                (rs, rowNum) -> masterVendorRecord(rs),
                id.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    // ----------------------------------------------------------------- lookups

    public List<LocationRecord> findLocations() {
        return jdbc.query("""
                        SELECT _id, L1Name, L2Name, L3Name, L4Name, L5Name, IsActive
                        FROM dbo.L5
                        ORDER BY L2Name, L3Name, L4Name, L5Name
                        """,
                (rs, rowNum) -> new LocationRecord(
                        rs.getString("_id"),
                        trim(rs.getString("L5Name")),
                        trim(rs.getString("L4Name")),
                        trim(rs.getString("L3Name")),
                        trim(rs.getString("L2Name")),
                        trim(rs.getString("L1Name")),
                        isActive(rs.getString("IsActive"))));
    }

    public String findDisplayName(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        List<String> names = jdbc.query("""
                        SELECT TOP 1 FirstName, LastName
                        FROM dbo.UserDetails
                        WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(LTRIM(RTRIM(?)))
                        """,
                (rs, rowNum) -> {
                    String first = trim(rs.getString("FirstName"));
                    String last = trim(rs.getString("LastName"));
                    return joinName(first, last);
                },
                username);
        return names.isEmpty() ? null : names.get(0);
    }

    public String findRoleName(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        List<String> roles = jdbc.query("""
                        SELECT TOP 1 RoleName
                        FROM dbo.UserDetails
                        WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(LTRIM(RTRIM(?)))
                        """,
                (rs, rowNum) -> trim(rs.getString("RoleName")),
                username);
        return roles.isEmpty() ? null : roles.get(0);
    }

    public List<ActivityOptionRecord> findActivitiesForEvent(String fotName,
                                                             String territoryName,
                                                             String squadName,
                                                             String unitName,
                                                             LocalDate startDate,
                                                             LocalDate endDate) {
        if (fotName == null || startDate == null || endDate == null) {
            return List.of();
        }
        String sql = """
                SELECT _id, DateOfGeneralActivity, ActivityValue, GeneralActivityValue,
                       GeneralActivityVillage, CreatedBy, GeneralActivityFarmersCount
                FROM dbo.GeneralActivities
                WHERE LTRIM(RTRIM(L5Name)) <> ''
                  AND LOWER(LTRIM(RTRIM(L5Name))) = LOWER(LTRIM(RTRIM(?)))
                  AND LOWER(LTRIM(RTRIM(COALESCE(L4Name, '')))) = LOWER(LTRIM(RTRIM(?)))
                  AND LOWER(LTRIM(RTRIM(COALESCE(L3Name, '')))) = LOWER(LTRIM(RTRIM(?)))
                  AND LOWER(LTRIM(RTRIM(COALESCE(L2Name, '')))) = LOWER(LTRIM(RTRIM(?)))
                  AND LEFT(DateOfGeneralActivity, 10) >= ?
                  AND LEFT(DateOfGeneralActivity, 10) <= ?
                ORDER BY DateOfGeneralActivity DESC, _id DESC
                """;
        return jdbc.query(sql, (rs, rowNum) -> {
            String activityValue = trim(rs.getString("ActivityValue"));
            String generalValue = trim(rs.getString("GeneralActivityValue"));
            String village = trim(rs.getString("GeneralActivityVillage"));
            String label = firstNonBlank(generalValue, activityValue, "Field activity");
            String detail = firstNonBlank(
                    activityValue != null && !activityValue.equalsIgnoreCase(label) ? activityValue : null,
                    village);
            return new ActivityOptionRecord(
                    rs.getString("_id"),
                    parseDatePrefix(rs.getString("DateOfGeneralActivity")),
                    label,
                    detail,
                    village,
                    trim(rs.getString("CreatedBy")),
                    trim(rs.getString("GeneralActivityFarmersCount")));
        }, fotName, safe(territoryName), safe(squadName), safe(unitName),
                startDate.toString(), endDate.toString());
    }

    // ------------------------------------------------------------------ helpers

    private static RowMapper<EventRecord> eventMapper() {
        return (rs, rowNum) -> new EventRecord(
                rs.getString("_id"),
                rs.getString("EventCode"),
                rs.getString("Title"),
                rs.getString("Purpose"),
                rs.getString("FotId"),
                rs.getString("FotName"),
                rs.getString("TerritoryName"),
                rs.getString("SquadName"),
                rs.getString("UnitName"),
                localDate(rs, "StartDate"),
                localDate(rs, "EndDate"),
                rs.getBigDecimal("RequestedAmount"),
                rs.getBigDecimal("ApprovedAmount"),
                rs.getBigDecimal("TotalDisbursed"),
                rs.getBigDecimal("TotalPaidToVendors"),
                rs.getString("Status"),
                rs.getString("CreatedBy"),
                rs.getString("CreatedByName"),
                localDateTime(rs, "CreatedOn"),
                localDateTime(rs, "SubmittedOn"),
                localDateTime(rs, "ApprovedOn"),
                rs.getString("ApprovedBy"),
                rs.getString("ApprovedByName"),
                localDateTime(rs, "SettlementSubmittedOn"),
                rs.getString("SettlementRemarks"),
                localDateTime(rs, "ClosedOn"),
                rs.getString("ClosedBy"),
                rs.getString("ClosedByName"),
                localDateTime(rs, "UpdatedOn"),
                rs.getString("UpdatedBy"));
    }

    private static RowMapper<FileMetaRecord> fileMetaMapper() {
        return (rs, rowNum) -> new FileMetaRecord(
                rs.getString("_id"),
                rs.getString("PaymentId"),
                rs.getString("Kind"),
                rs.getString("FileName"),
                rs.getString("ContentType"),
                rs.getLong("SizeBytes"),
                rs.getString("UploadedBy"),
                localDateTime(rs, "UploadedOn"));
    }

    private static LocalDate localDate(ResultSet rs, String column) throws SQLException {
        Date value = rs.getDate(column);
        return value == null ? null : value.toLocalDate();
    }

    private static LocalDateTime localDateTime(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }

    private static Date sqlDate(LocalDate value) {
        return value == null ? null : Date.valueOf(value);
    }

    private static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private static String trim(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static boolean isActive(String value) {
        String normalized = trim(value);
        if (normalized == null) {
            return false;
        }
        String lower = normalized.toLowerCase(Locale.ROOT);
        return lower.equals("1") || lower.equals("true") || lower.equals("yes");
    }

    private static VendorRecord masterVendorRecord(ResultSet rs) throws SQLException {
        String raw = rs.getString("__mongo_raw");
        String mobile = null;
        String gstin = null;
        if (raw != null && raw.contains("__vendorProfileVersion")) {
            try {
                JsonNode node = JSON.readTree(raw);
                if (node != null) {
                    mobile = jsonText(node, "mobile");
                    gstin = jsonText(node, "gstNumber");
                }
            } catch (Exception ignored) {
                // Legacy raw payloads are not JSON; treat them as having no extended profile.
            }
        }
        return new VendorRecord(
                trim(rs.getString("_id")),
                trim(rs.getString("VendorName")),
                mobile,
                gstin,
                isActive(rs.getString("IsActive")));
    }

    private static String jsonText(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        return trim(child.asText());
    }

    private static String joinName(String first, String last) {
        if (first == null && last == null) {
            return null;
        }
        if (first == null) {
            return last;
        }
        if (last == null) {
            return first;
        }
        return first + " " + last;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            String trimmed = trim(value);
            if (trimmed != null) {
                return trimmed;
            }
        }
        return null;
    }

    private static LocalDate parseDatePrefix(String value) {
        String raw = trim(value);
        if (raw == null) {
            return null;
        }
        try {
            return LocalDate.parse(raw.substring(0, Math.min(10, raw.length())));
        } catch (DateTimeParseException | StringIndexOutOfBoundsException ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------ records

    public record EventRecord(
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
            LocalDateTime updatedOn,
            String updatedBy) {
    }

    public record FileMetaRecord(
            String id,
            String paymentId,
            String kind,
            String fileName,
            String contentType,
            long sizeBytes,
            String uploadedBy,
            LocalDateTime uploadedOn) {
    }

    public record FileDataRecord(FileMetaRecord meta, byte[] data) {
    }

    public record ActionRecord(
            String id,
            String action,
            String fromStatus,
            String toStatus,
            String byUserName,
            String byName,
            LocalDateTime onDate,
            String remarks) {
    }

    public record DisbursementRecord(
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

    public record VendorRecord(
            String id,
            String name,
            String mobile,
            String gstin,
            boolean active) {
    }

    public record VendorPaymentRecord(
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
            String recordedBy,
            String recordedByName,
            LocalDateTime recordedOn) {
    }

    public record PaymentActivityRecord(
            String paymentId,
            String activityId,
            LocalDate activityDate,
            String activityLabel,
            String activityDetail) {
    }

    public record LocationRecord(
            String id,
            String fotName,
            String territoryName,
            String squadName,
            String unitName,
            String countryName,
            boolean active) {
    }

    public record ActivityOptionRecord(
            String id,
            LocalDate date,
            String label,
            String detail,
            String village,
            String officerName,
            String growers) {
    }
}
