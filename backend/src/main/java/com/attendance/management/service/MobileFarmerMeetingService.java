package com.attendance.management.service;

import com.attendance.management.dto.EffectivePermissionsDto;
import com.attendance.management.dto.MobileActivityCatalogDto;
import com.attendance.management.dto.MobileFarmerMeetingDto;
import com.attendance.management.dto.RbacFeatureDto;
import com.attendance.management.exception.ForbiddenException;
import com.attendance.management.exception.InvalidCredentialsException;
import com.attendance.management.exception.InvalidFilterException;
import com.attendance.management.exception.ResourceNotFoundException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Farmer Meeting form options, five-photo submission, detail and photo serving.
 *
 * <p>Legacy activity columns store photo references as text and there is no
 * existing binary/object-storage implementation in this backend. The additive
 * local file store writes references into the existing GeneralActivities
 * columns; no new database table is required.</p>
 */
@Service
public class MobileFarmerMeetingService {

    private static final String FEATURE_ID = "FT0028";
    private static final String CATEGORY_ID = FarmerEngagementActivities.CATEGORY_ID;
    private static final int MIN_PHOTOS = 1;
    private static final int MAX_PHOTOS = 5;
    private static final long MAX_PHOTO_BYTES = 10L * 1024L * 1024L;
    private static final String NO_FOT_ASSIGNMENT =
            "No FOT is assigned to your account. Contact your administrator.";
    private static final DateTimeFormatter API_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter NOW = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final JdbcTemplate jdbc;
    private final RbacService rbacService;
    private final MobileActivityCatalogService catalogService;
    private final MobileFotAssignmentService fotAssignmentService;
    private final ObjectMapper objectMapper;
    private final Path uploadRoot;

    public MobileFarmerMeetingService(
            JdbcTemplate jdbc,
            RbacService rbacService,
            MobileActivityCatalogService catalogService,
            MobileFotAssignmentService fotAssignmentService,
            ObjectMapper objectMapper,
            @Value("${app.farmer-meeting.upload-dir:uploads/farmer-meetings}") String uploadDir) {
        this.jdbc = jdbc;
        this.rbacService = rbacService;
        this.catalogService = catalogService;
        this.fotAssignmentService = fotAssignmentService;
        this.objectMapper = objectMapper;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Transactional(readOnly = true)
    public MobileFarmerMeetingDto.Options options(String username) {
        Context context = requireFeature(username, false);
        List<MobileFarmerMeetingDto.FotOption> fots =
                fotAssignmentService.assignedFots(context.username(), context.tenantId());
        String assignmentMessage = fots.isEmpty() ? NO_FOT_ASSIGNMENT : null;

        List<MobileFarmerMeetingDto.BrandOption> brands = jdbc.query("""
                SELECT BrandId,
                       COALESCE(NULLIF(LTRIM(RTRIM(JSON_VALUE(BrandName, '$.en'))), ''),
                                NULLIF(LTRIM(RTRIM(en)), ''), BrandId) AS BrandLabel
                FROM dbo.Brand
                WHERE IsActive = '1'
                  AND (TenantId IS NULL OR LTRIM(RTRIM(TenantId)) = '' OR TenantId = ?)
                ORDER BY BrandLabel
                """, (rs, rowNum) -> new MobileFarmerMeetingDto.BrandOption(
                text(rs.getString("BrandId")), text(rs.getString("BrandLabel"))),
                context.tenantId());

        List<MobileFarmerMeetingDto.CropOption> crops = jdbc.query("""
                SELECT CropId,
                       COALESCE(NULLIF(LTRIM(RTRIM(JSON_VALUE(CropName, '$.en'))), ''),
                                NULLIF(LTRIM(RTRIM(en)), ''), CropId) AS CropLabel
                FROM dbo.Crop
                WHERE IsActive = '1' AND TenantId = ?
                ORDER BY CropLabel
                """, (rs, rowNum) -> new MobileFarmerMeetingDto.CropOption(
                text(rs.getString("CropId")), text(rs.getString("CropLabel"))),
                context.tenantId());

        return new MobileFarmerMeetingDto.Options(fots, brands, crops, assignmentMessage);
    }

    @Transactional(readOnly = true)
    public List<MobileFarmerMeetingDto.VillageOption> villages(
            String username, String fotId, String search) {
        Context context = requireFeature(username, false);
        String normalizedFot = required(fotId, "FOT is required.");
        requireAssignedFot(context, normalizedFot);
        if (findFot(context.tenantId(), normalizedFot) == null) {
            throw new ResourceNotFoundException("FOT not found.");
        }
        String like = "%" + normalize(search) + "%";
        return jdbc.query("""
                SELECT L5Id, L5Name
                FROM dbo.L5
                WHERE IsActive = '1' AND TenantId = ? AND L4Id = ?
                  AND (? = '%%' OR LOWER(L5Name) LIKE ?)
                ORDER BY L5Name
                """, (rs, rowNum) -> new MobileFarmerMeetingDto.VillageOption(
                text(rs.getString("L5Id")), text(rs.getString("L5Name")),
                normalizedFot), context.tenantId(), normalizedFot, like, like);
    }

    @Transactional
    public MobileFarmerMeetingDto.SubmitResult submit(
            String username,
            String activityIdValue,
            String fotIdValue,
            String activityDateValue,
            String brandIdValue,
            String cropIdValue,
            String villageIdValue,
            String locationVillageValue,
            String farmersCountValue,
            String remarksValue,
            String clientRequestIdValue,
            String photoMetadataValue,
            MultipartFile[] photos) {
        Context context = requireFeature(username, true);
        String activityId = FarmerEngagementActivities.resolve(activityIdValue);
        if (!FarmerEngagementActivities.isSupported(activityId)) {
            throw new InvalidFilterException(
                    "This activity does not use the shared Farmer Engagement form.");
        }
        String fotId = required(fotIdValue, "FOT is required.");
        String brandId = required(brandIdValue, "Brand is required.");
        String cropId = required(cropIdValue, "Crop is required.");
        String legacyVillageId = trim(villageIdValue);
        String locationVillage = trim(locationVillageValue);
        if (locationVillage.isEmpty() && legacyVillageId.isEmpty()) {
            throw new InvalidFilterException("Location/Village is required.");
        }
        if (locationVillage.length() > 200) {
            throw new InvalidFilterException("Location/Village cannot exceed 200 characters.");
        }
        LocalDate activityDate = parseDate(activityDateValue);
        int farmersCount = parsePositiveInt(farmersCountValue);
        String remarks = trim(remarksValue);
        if (remarks.length() > 2000) {
            throw new InvalidFilterException("Remarks cannot exceed 2000 characters.");
        }
        String clientRequestId = trim(clientRequestIdValue);
        if (!clientRequestId.isEmpty() && !clientRequestId.matches("[A-Za-z0-9_-]{1,100}")) {
            throw new InvalidFilterException("Invalid client request id.");
        }
        requireAssignedFot(context, fotId);
        validatePhotos(photos);
        List<MobileFarmerMeetingDto.PhotoCaptureMetadata> captureMetadata =
                PhotoCaptureMetadataValidator.parseAndValidate(
                        photoMetadataValue, photos.length, objectMapper, Instant.now());

        FotRow fot = findFot(context.tenantId(), fotId);
        if (fot == null) {
            throw new InvalidFilterException("Selected FOT is not available.");
        }
        String brandName = findBrand(context.tenantId(), brandId);
        String cropName = findCrop(context.tenantId(), cropId);
        VillageRow legacyVillage = null;
        if (locationVillage.isEmpty()) {
            legacyVillage = findVillage(context.tenantId(), fotId, legacyVillageId);
            locationVillage = legacyVillage.name();
        }
        MobileActivityCatalogDto.Selection selection =
                catalogService.resolveSelection(context.tenantId(), CATEGORY_ID, activityId);

        if (!clientRequestId.isEmpty()) {
            List<String> existing = jdbc.query("""
                    SELECT TOP 1 _id FROM dbo.GeneralActivities
                    WHERE CreatedBy = ? AND GeneralActivity = ? AND JsonData LIKE ?
                    """, (rs, rowNum) -> rs.getString("_id"), context.username(),
                    selection.itemCode(), "%\"ClientRequestId\":\"" + clientRequestId + "\"%");
            if (!existing.isEmpty()) {
                return new MobileFarmerMeetingDto.SubmitResult(
                        existing.get(0), selection.itemName() + " already submitted.", photos.length);
            }
        }

        String id = newId();
        String localId = UUID.randomUUID().toString();
        String now = OffsetDateTime.now().format(NOW);
        String legacyVillageValue = legacyVillage == null ? null : legacyVillage.id();
        ObjectNode metadata = buildMetadata(
                clientRequestId, selection, fot, activityDate, brandId, brandName,
                cropId, cropName, locationVillage, legacyVillageValue,
                farmersCount, remarks, localId, now);
        String l5Id = legacyVillage == null ? "" : legacyVillage.id();
        String l5Name = legacyVillage == null ? "" : legacyVillage.name();

        jdbc.update("""
                INSERT INTO dbo.GeneralActivities
                (_id, GeneralActivityId, GeneralLocalId, GeneralActivity, Activity,
                 GeneralActivityValue, ActivityValue, GeneralActivityFarmersCount,
                 CropValue, BrandValue, GeneralActivityRemarks, DateOfGeneralActivity,
                 Status, IsSync, Expense, ExpenseRequired, FirstName, RoleId, RoleName,
                 CreatedBy, CreatedDate, LocalCreatedDate, UpdatedBy, UpdatedDate,
                 L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name,
                 L5Id, L5Name, GeneralActivityVillage, TenantId, TenantName, JsonData)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'Completed', '0', '0.0', '0',
                        ?, ?, ?, ?, ?, ?, '', '',
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id, localId, localId, selection.itemCode(), selection.categoryCode(),
                selection.itemName(), selection.categoryName(), Integer.toString(farmersCount),
                cropName, brandName, remarks, activityDate.toString(),
                context.firstName(), context.roleId(), context.roleName(),
                context.username(), now, now,
                fot.l1Id(), fot.l1Name(), fot.l2Id(), fot.l2Name(),
                fot.l3Id(), fot.l3Name(), fot.l4Id(), fot.l4Name(),
                l5Id, l5Name, locationVillage,
                context.tenantId(), context.tenantName(), metadata.toString());

        List<MobileFarmerMeetingDto.PhotoInfo> savedPhotos = new ArrayList<>();
        try {
            Files.createDirectories(uploadRoot);
            ArrayNode photoArray = objectMapper.createArrayNode();
            for (int i = 0; i < photos.length; i++) {
                MultipartFile file = photos[i];
                int sequence = i + 1;
                String storedName = storedFileName(id, sequence, file.getOriginalFilename());
                Path target = uploadRoot.resolve(storedName).normalize();
                if (!target.startsWith(uploadRoot)) {
                    throw new InvalidFilterException("Invalid photo filename.");
                }
                Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
                registerRollbackCleanup(target);
                String url = "/api/mobile/farmer-meetings/photos/" + storedName;
                MobileFarmerMeetingDto.PhotoCaptureMetadata capture = captureMetadata.get(i);
                MobileFarmerMeetingDto.PhotoInfo info = new MobileFarmerMeetingDto.PhotoInfo(
                        UUID.randomUUID().toString(), sequence,
                        file.getOriginalFilename(), storedName,
                        file.getContentType(), file.getSize(), url, now, capture);
                savedPhotos.add(info);
                ObjectNode photoNode = objectMapper.createObjectNode();
                photoNode.put("PhotoId", info.photoId());
                photoNode.put("Sequence", info.sequence());
                photoNode.put("OriginalFileName", info.originalFileName());
                photoNode.put("StoredName", info.storedName());
                photoNode.put("ContentType", info.contentType());
                photoNode.put("Size", info.size());
                photoNode.put("Url", info.url());
                photoNode.put("UploadedAt", info.uploadedAt());
                photoNode.set("Capture", objectMapper.valueToTree(capture));
                photoArray.add(photoNode);
            }
            ((ObjectNode) metadata.get("FarmerMeeting")).set("Photos", photoArray);
            MobileFarmerMeetingDto.PhotoCaptureMetadata primaryCapture = captureMetadata.get(0);
            String primaryLatitude = Double.toString(primaryCapture.latitude());
            String primaryLongitude = Double.toString(primaryCapture.longitude());
            jdbc.update("""
                    UPDATE dbo.GeneralActivities
                    SET JsonData = ?,
                        GeneralActivityPhoto1 = ?, GeneralActivityPhoto2 = ?,
                        GeneralActivityPhoto3 = ?, GeneralActivityPhoto4 = ?,
                        GeneralActivityPhoto5 = ?,
                        Photo1 = ?, Photo2 = ?, Photo3 = ?, Photo4 = ?, Photo5 = ?,
                        Latitude = ?, Longitude = ?, Lattitude = ?, LatLong = ?
                    WHERE _id = ?
                    """,
                    metadata.toString(),
                    urlAt(savedPhotos, 0), urlAt(savedPhotos, 1), urlAt(savedPhotos, 2),
                    urlAt(savedPhotos, 3), urlAt(savedPhotos, 4),
                    urlAt(savedPhotos, 0), urlAt(savedPhotos, 1), urlAt(savedPhotos, 2),
                    urlAt(savedPhotos, 3), urlAt(savedPhotos, 4),
                    primaryLatitude, primaryLongitude, primaryLatitude,
                    primaryLatitude + "," + primaryLongitude, id);
        } catch (IOException ex) {
            deleteFiles(savedPhotos);
            throw new InvalidFilterException("Activity photos could not be stored.");
        } catch (RuntimeException ex) {
            deleteFiles(savedPhotos);
            throw ex;
        }
        return new MobileFarmerMeetingDto.SubmitResult(
                id, selection.itemName() + " submitted successfully.", photos.length);
    }

    @Transactional(readOnly = true)
    public MobileFarmerMeetingDto.Detail detail(String username, String activityId) {
        Context context = requireFeature(username, false);
        List<DetailRow> rows = jdbc.query("""
                SELECT _id, GeneralActivity, GeneralActivityValue, ActivityValue,
                       DateOfGeneralActivity, BrandValue, CropValue,
                       L4Id, L4Name, L5Id, L5Name,
                       COALESCE(NULLIF(LTRIM(RTRIM(GeneralActivityVillage)), ''),
                                NULLIF(LTRIM(RTRIM(L5Name)), '')) AS VillageName,
                       GeneralActivityFarmersCount, GeneralActivityRemarks,
                       CreatedBy, TenantId, JsonData
                FROM dbo.GeneralActivities
                WHERE _id = ? AND CreatedBy = ? AND TenantId = ?
                """, (rs, rowNum) -> new DetailRow(
                text(rs.getString("_id")),
                text(rs.getString("GeneralActivity")),
                text(rs.getString("GeneralActivityValue")),
                text(rs.getString("ActivityValue")),
                text(rs.getString("DateOfGeneralActivity")),
                text(rs.getString("BrandValue")),
                text(rs.getString("CropValue")),
                text(rs.getString("L4Id")),
                text(rs.getString("L4Name")),
                text(rs.getString("L5Id")),
                text(rs.getString("VillageName")),
                text(rs.getString("GeneralActivityFarmersCount")),
                text(rs.getString("GeneralActivityRemarks")),
                text(rs.getString("CreatedBy")),
                text(rs.getString("TenantId")),
                text(rs.getString("JsonData"))),
                trim(activityId), context.username(), context.tenantId());
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Activity not found.");
        }
        DetailRow row = rows.get(0);
        List<MobileFarmerMeetingDto.PhotoInfo> photos = parsePhotos(row.jsonData());
        if (photos.isEmpty()) {
            photos = photosFromColumns(row.id());
        }
        return new MobileFarmerMeetingDto.Detail(
                row.id(), row.fotId(), row.fotName(), row.activityDate(),
                null, row.brandName(), null, row.cropName(),
                row.villageId(), row.villageName(), parseInt(row.farmersCount()),
                row.remarks(), photos, row.createdBy(), row.tenantId(),
                row.activityId(), row.activityName(), row.activityCategory());
    }

    @Transactional(readOnly = true)
    /**
     * Serves a stored farmer-meeting photo by its unguessable stored filename.
     * Used by the public media route so mobile image components can load
     * photos without an Authorization header.
     */
    public Resource photoFile(String storedName) {
        String name = storedName == null ? "" : storedName;
        String safeName = name.isEmpty() ? "" : Paths.get(name).getFileName().toString();
        if (!safeName.equals(name) || !safeName.matches("[A-Za-z0-9._-]+")) {
            throw new ResourceNotFoundException("Photo not found.");
        }
        Path file = uploadRoot.resolve(safeName).normalize();
        if (!file.startsWith(uploadRoot) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Photo not found.");
        }
        return new FileSystemResource(file);
    }

    public Resource photo(String username, String storedName) {
        Context context = requireFeature(username, false);
        String safeName = Paths.get(storedName).getFileName().toString();
        if (!safeName.equals(storedName) || !safeName.matches("[A-Za-z0-9._-]+")) {
            throw new ResourceNotFoundException("Photo not found.");
        }
        String url = "/api/mobile/farmer-meetings/photos/" + safeName;
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM dbo.GeneralActivities
                WHERE CreatedBy = ? AND TenantId = ?
                  AND (GeneralActivityPhoto1 = ? OR GeneralActivityPhoto2 = ?
                       OR GeneralActivityPhoto3 = ? OR GeneralActivityPhoto4 = ?
                       OR GeneralActivityPhoto5 = ?)
                """, Integer.class, context.username(), context.tenantId(),
                url, url, url, url, url);
        if (count == null || count == 0) {
            throw new ResourceNotFoundException("Photo not found.");
        }
        Path file = uploadRoot.resolve(safeName).normalize();
        if (!file.startsWith(uploadRoot) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Photo not found.");
        }
        return new FileSystemResource(file);
    }

    private void validatePhotos(MultipartFile[] photos) {
        if (photos == null || photos.length < MIN_PHOTOS) {
            throw new InvalidFilterException("At least one photo is required.");
        }
        if (photos.length > MAX_PHOTOS) {
            throw new InvalidFilterException("A maximum of five photos is allowed.");
        }
        for (MultipartFile file : photos) {
            if (file == null || file.isEmpty()) {
                throw new InvalidFilterException("Each selected photo must contain an image.");
            }
            if (file.getSize() > MAX_PHOTO_BYTES) {
                throw new InvalidFilterException("Each photo must be 10 MB or smaller.");
            }
            String type = trim(file.getContentType()).toLowerCase(Locale.ROOT);
            if (!(type.equals("image/jpeg") || type.equals("image/jpg")
                    || type.equals("image/png") || type.equals("image/webp"))) {
                throw new InvalidFilterException("Photos must be JPEG, PNG or WEBP images.");
            }
        }
    }

    private ObjectNode buildMetadata(
            String clientRequestId,
            MobileActivityCatalogDto.Selection selection,
            FotRow fot,
            LocalDate activityDate,
            String brandId,
            String brandName,
            String cropId,
            String cropName,
            String locationVillage,
            String legacyVillageId,
            int farmersCount,
            String remarks,
            String localId,
            String createdAt) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("GeneralActivity", selection.itemCode());
        root.put("GeneralActivityValue", selection.itemName());
        root.put("Activity", selection.categoryCode());
        root.put("ActivityValue", selection.categoryName());
        root.put("GeneralActivityFarmersCount", Integer.toString(farmersCount));
        root.put("Brand", brandId);
        root.put("BrandValue", brandName);
        root.put("Crop", cropId);
        root.put("CropValue", cropName);
        root.put("GeneralActivityVillage", locationVillage);
        root.put("L5Value", locationVillage);
        root.put("GeneralActivityRemarks", remarks);
        root.put("DateOfGeneralActivity", activityDate.toString());
        root.put("GeneralLocalId", localId);
        root.put("LocalCreatedDate", createdAt);
        root.put("ClientRequestId", clientRequestId);
        ObjectNode meeting = root.putObject("FarmerMeeting");
        meeting.put("ActivityId", selection.itemCode());
        meeting.put("ActivityName", selection.itemName());
        meeting.put("ActivityCategory", selection.categoryName());
        meeting.put("FotId", fot.l4Id());
        meeting.put("FotName", fot.l4Name());
        meeting.put("BrandId", brandId);
        meeting.put("BrandName", brandName);
        meeting.put("CropId", cropId);
        meeting.put("CropName", cropName);
        if (legacyVillageId == null || legacyVillageId.isEmpty()) {
            meeting.putNull("VillageId");
        } else {
            meeting.put("VillageId", legacyVillageId);
        }
        meeting.put("VillageName", locationVillage);
        meeting.put("LocationVillage", locationVillage);
        meeting.put("FarmersCount", farmersCount);
        meeting.put("Remarks", remarks);
        meeting.put("ActivityDate", activityDate.toString());
        return root;
    }

    private List<MobileFarmerMeetingDto.PhotoInfo> parsePhotos(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JsonNode array = objectMapper.readTree(json).path("FarmerMeeting").path("Photos");
            if (!array.isArray()) {
                return List.of();
            }
            List<MobileFarmerMeetingDto.PhotoInfo> photos = new ArrayList<>();
            for (JsonNode node : array) {
                photos.add(new MobileFarmerMeetingDto.PhotoInfo(
                        node.path("PhotoId").asText(null),
                        node.path("Sequence").asInt(),
                        node.path("OriginalFileName").asText(null),
                        node.path("StoredName").asText(null),
                        node.path("ContentType").asText(null),
                        node.path("Size").asLong(),
                        node.path("Url").asText(null),
                        node.path("UploadedAt").asText(null),
                        parseCaptureMetadata(node.get("Capture"))));
            }
            return photos;
        } catch (IOException ex) {
            return List.of();
        }
    }

    private MobileFarmerMeetingDto.PhotoCaptureMetadata parseCaptureMetadata(JsonNode node) {
        if (node == null || node.isNull() || !node.isObject() || node.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.treeToValue(node, MobileFarmerMeetingDto.PhotoCaptureMetadata.class);
        } catch (IOException | IllegalArgumentException ex) {
            return null;
        }
    }

    private List<MobileFarmerMeetingDto.PhotoInfo> photosFromColumns(String activityId) {
        List<List<String>> rows = jdbc.query("""
                SELECT GeneralActivityPhoto1, GeneralActivityPhoto2, GeneralActivityPhoto3,
                       GeneralActivityPhoto4, GeneralActivityPhoto5
                FROM dbo.GeneralActivities WHERE _id = ?
                """, (rs, rowNum) -> List.of(
                value(rs.getString("GeneralActivityPhoto1")),
                value(rs.getString("GeneralActivityPhoto2")),
                value(rs.getString("GeneralActivityPhoto3")),
                value(rs.getString("GeneralActivityPhoto4")),
                value(rs.getString("GeneralActivityPhoto5"))), activityId);
        if (rows.isEmpty()) {
            return List.of();
        }
        List<String> urls = rows.get(0);
        List<MobileFarmerMeetingDto.PhotoInfo> photos = new ArrayList<>();
        for (int i = 0; i < urls.size(); i++) {
            String url = urls.get(i);
            if (!url.isEmpty()) {
                photos.add(new MobileFarmerMeetingDto.PhotoInfo(
                        null, i + 1, null, url.substring(url.lastIndexOf('/') + 1),
                        null, 0, url, null, null));
            }
        }
        return photos;
    }

    private void requireAssignedFot(Context context, String fotId) {
        List<MobileFarmerMeetingDto.FotOption> assigned =
                fotAssignmentService.assignedFots(context.username(), context.tenantId());
        if (assigned.isEmpty()) {
            throw new ForbiddenException(NO_FOT_ASSIGNMENT);
        }
        boolean permitted = assigned.stream().anyMatch(fot ->
                fot.id().equalsIgnoreCase(trim(fotId)));
        if (!permitted) {
            throw new ForbiddenException(
                    "The selected FOT is not assigned to your account.");
        }
    }

    private FotRow findFot(String tenantId, String fotId) {
        List<FotRow> rows = jdbc.query("""
                SELECT L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L4Id, L4Name
                FROM dbo.L4 WHERE TenantId = ? AND IsActive = '1' AND L4Id = ?
                """, (rs, rowNum) -> new FotRow(
                text(rs.getString("L1Id")), text(rs.getString("L1Name")),
                text(rs.getString("L2Id")), text(rs.getString("L2Name")),
                text(rs.getString("L3Id")), text(rs.getString("L3Name")),
                text(rs.getString("L4Id")), text(rs.getString("L4Name"))),
                tenantId, trim(fotId));
        return rows.isEmpty() ? null : rows.get(0);
    }

    private String findBrand(String tenantId, String brandId) {
        List<String> names = jdbc.query("""
                SELECT COALESCE(NULLIF(LTRIM(RTRIM(JSON_VALUE(BrandName, '$.en'))), ''),
                                NULLIF(LTRIM(RTRIM(en)), ''), BrandId) AS BrandLabel
                FROM dbo.Brand
                WHERE BrandId = ? AND IsActive = '1'
                  AND (TenantId IS NULL OR LTRIM(RTRIM(TenantId)) = '' OR TenantId = ?)
                """, (rs, rowNum) -> text(rs.getString("BrandLabel")), trim(brandId), tenantId);
        if (names.isEmpty()) {
            throw new InvalidFilterException("Selected brand is not available.");
        }
        return names.get(0);
    }

    private String findCrop(String tenantId, String cropId) {
        List<String> names = jdbc.query("""
                SELECT COALESCE(NULLIF(LTRIM(RTRIM(JSON_VALUE(CropName, '$.en'))), ''),
                                NULLIF(LTRIM(RTRIM(en)), ''), CropId) AS CropLabel
                FROM dbo.Crop
                WHERE CropId = ? AND TenantId = ? AND IsActive = '1'
                """, (rs, rowNum) -> text(rs.getString("CropLabel")), trim(cropId), tenantId);
        if (names.isEmpty()) {
            throw new InvalidFilterException("Selected crop is not available.");
        }
        return names.get(0);
    }

    private VillageRow findVillage(String tenantId, String fotId, String villageId) {
        List<VillageRow> rows = jdbc.query("""
                SELECT L5Id, L5Name FROM dbo.L5
                WHERE TenantId = ? AND L4Id = ? AND L5Id = ? AND IsActive = '1'
                """, (rs, rowNum) -> new VillageRow(
                text(rs.getString("L5Id")), text(rs.getString("L5Name"))),
                tenantId, trim(fotId), trim(villageId));
        if (rows.isEmpty()) {
            throw new InvalidFilterException("Selected location/village is not available.");
        }
        return rows.get(0);
    }

    private Context requireFeature(String username, boolean write) {
        String normalized = trim(username);
        if (normalized.isEmpty()) {
            throw new InvalidCredentialsException();
        }
        EffectivePermissionsDto permissions = rbacService.effectivePermissions(normalized);
        if (!permissions.active()) {
            throw new InvalidCredentialsException();
        }
        RbacFeatureDto grant = permissions.permissions() == null ? null
                : permissions.permissions().stream()
                        .filter(feature -> feature.granted()
                                && FEATURE_ID.equalsIgnoreCase(feature.featureId()))
                        .findFirst().orElse(null);
        if (grant == null) {
            throw new ForbiddenException("The Add Activity feature is not enabled for this account.");
        }
        if (write && grant.readOnly()) {
            throw new ForbiddenException("The Add Activity feature is read-only for this account.");
        }
        String tenantId = text(permissions.tenantId());
        if (tenantId == null) {
            throw new ForbiddenException("The account has no tenant scope.");
        }
        UserRow user = loadUser(normalized);
        if (user == null) {
            throw new InvalidCredentialsException();
        }
        return new Context(
                user.username(), user.firstName(), user.l2Id(),
                user.roleId(), user.roleName(), tenantId,
                text(permissions.tenantName()) == null ? user.tenantName() : permissions.tenantName());
    }

    private UserRow loadUser(String username) {
        List<UserRow> rows = jdbc.query("""
                SELECT UserName, FirstName, L2Id, RoleId, RoleName, TenantName
                FROM dbo.UserDetails WHERE LOWER(LTRIM(RTRIM(UserName))) = LOWER(?)
                """, (rs, rowNum) -> new UserRow(
                text(rs.getString("UserName")), text(rs.getString("FirstName")),
                text(rs.getString("L2Id")), text(rs.getString("RoleId")),
                text(rs.getString("RoleName")), text(rs.getString("TenantName"))), username);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void registerRollbackCleanup(Path file) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    try {
                        Files.deleteIfExists(file);
                    } catch (IOException ignored) {
                        // Best effort.
                    }
                }
            }
        });
    }

    private void deleteFiles(List<MobileFarmerMeetingDto.PhotoInfo> photos) {
        for (MobileFarmerMeetingDto.PhotoInfo photo : photos) {
            if (photo.storedName() == null) {
                continue;
            }
            try {
                Files.deleteIfExists(uploadRoot.resolve(photo.storedName()).normalize());
            } catch (IOException ignored) {
                // Best effort.
            }
        }
    }

    private String storedFileName(String activityId, int sequence, String originalName) {
        String ext = extension(originalName);
        return activityId + "_" + sequence + "_"
                + UUID.randomUUID().toString().replace("-", "") + "." + ext;
    }

    private static String extension(String originalName) {
        String name = trim(originalName);
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (ext.matches("[a-z0-9]{2,5}")) {
                return ext;
            }
        }
        return "jpg";
    }

    private static String urlAt(List<MobileFarmerMeetingDto.PhotoInfo> photos, int index) {
        return index < photos.size() ? photos.get(index).url() : null;
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(trim(value), API_DATE);
        } catch (DateTimeParseException ex) {
            throw new InvalidFilterException("Date of activity must use yyyy-MM-dd.");
        }
    }

    private static int parsePositiveInt(String value) {
        try {
            int parsed = Integer.parseInt(trim(value));
            if (parsed <= 0) {
                throw new InvalidFilterException("Number of farmers must be greater than zero.");
            }
            return parsed;
        } catch (NumberFormatException ex) {
            throw new InvalidFilterException("Number of farmers must be a positive integer.");
        }
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(trim(value));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String required(String value, String message) {
        String normalized = trim(value);
        if (normalized.isEmpty()) {
            throw new InvalidFilterException(message);
        }
        return normalized;
    }

    private static String normalize(String value) {
        return trim(value).toLowerCase(Locale.ROOT);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String value(String value) {
        return trim(value);
    }

    private static String text(String value) {
        String trimmed = trim(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String newId() {
        return String.valueOf(System.currentTimeMillis())
                + String.format("%05d", ThreadLocalRandom.current().nextInt(0, 100000));
    }

    private record Context(
            String username,
            String firstName,
            String l2Id,
            String roleId,
            String roleName,
            String tenantId,
            String tenantName) {
    }

    private record UserRow(
            String username,
            String firstName,
            String l2Id,
            String roleId,
            String roleName,
            String tenantName) {
    }

    private record FotRow(
            String l1Id, String l1Name,
            String l2Id, String l2Name,
            String l3Id, String l3Name,
            String l4Id, String l4Name) {
    }

    private record VillageRow(String id, String name) {
    }

    private record DetailRow(
            String id,
            String activityId,
            String activityName,
            String activityCategory,
            String activityDate,
            String brandName,
            String cropName,
            String fotId,
            String fotName,
            String villageId,
            String villageName,
            String farmersCount,
            String remarks,
            String createdBy,
            String tenantId,
            String jsonData) {
    }
}
