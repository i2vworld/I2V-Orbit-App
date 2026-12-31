package com.attendance.management.controller;

import com.attendance.management.dto.AdvanceDtos;
import com.attendance.management.service.AdvanceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/** Event Advances workflow API. */
@RestController
@RequestMapping("/api/advances")
@Validated
public class AdvanceController {

    private final AdvanceService service;
    private final ObjectMapper objectMapper;

    public AdvanceController(AdvanceService service, ObjectMapper objectMapper) {
        this.service = service;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/locations")
    public List<AdvanceDtos.LocationOption> locations() {
        return service.locations();
    }

    @GetMapping("/vendors")
    public List<AdvanceDtos.VendorOption> vendors(
            @RequestParam(required = false) String search) {
        return service.vendors(search);
    }

    @GetMapping("/counts")
    public AdvanceDtos.Counts counts() {
        return service.counts();
    }

    @GetMapping("/notifications")
    public List<AdvanceDtos.Notification> notifications() {
        return service.notifications();
    }

    @GetMapping
    public AdvanceDtos.ListPage list(
            @RequestParam(required = false, defaultValue = "all") String scope,
            @RequestParam(required = false) List<String> status,
            @RequestParam(required = false) String fotId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "25") int pageSize) {
        return service.list(scope, status, fotId, fromDate, toDate, search, page, pageSize);
    }

    @GetMapping("/{id}")
    public AdvanceDtos.EventDetail get(@PathVariable String id) {
        return service.get(id);
    }

    @GetMapping("/{id}/activities")
    public List<AdvanceDtos.ActivityOption> activities(
            @PathVariable String id,
            @RequestParam(required = false) String search) {
        return service.activities(id, search);
    }

    @GetMapping("/{id}/files/{fileId}")
    public ResponseEntity<byte[]> file(@PathVariable String id, @PathVariable String fileId) {
        AdvanceDtos.DownloadFile file = service.file(id, fileId);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(file.contentType());
        } catch (RuntimeException ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        String disposition = ContentDisposition.inline()
                .filename(file.fileName(), StandardCharsets.UTF_8)
                .build()
                .toString();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .body(file.bytes());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdvanceDtos.EventDetail> create(
            @RequestParam("payload") String payload,
            @RequestParam(value = "files", required = false) List<MultipartFile> files) {
        AdvanceDtos.UpsertRequest request = parsePayload(payload, AdvanceDtos.UpsertRequest.class);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, files));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdvanceDtos.EventDetail update(
            @PathVariable String id,
            @RequestParam("payload") String payload,
            @RequestParam(value = "files", required = false) List<MultipartFile> files) {
        AdvanceDtos.UpsertRequest request = parsePayload(payload, AdvanceDtos.UpsertRequest.class);
        return service.update(id, request, files);
    }

    @PostMapping("/{id}/submit")
    public AdvanceDtos.EventDetail submit(@PathVariable String id) {
        return service.submit(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/decision")
    public AdvanceDtos.EventDetail decide(
            @PathVariable String id,
            @RequestBody AdvanceDtos.DecisionRequest request) {
        return service.decide(id, request);
    }

    @PostMapping("/{id}/disbursements")
    public AdvanceDtos.EventDetail addDisbursement(
            @PathVariable String id,
            @RequestBody AdvanceDtos.DisbursementRequest request) {
        return service.addDisbursement(id, request);
    }

    @PostMapping(value = "/{id}/vendor-payments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdvanceDtos.EventDetail> addVendorPayment(
            @PathVariable String id,
            @RequestParam("payload") String payload,
            @RequestParam(value = "files", required = false) List<MultipartFile> files) {
        AdvanceDtos.VendorPaymentRequest request = parsePayload(payload, AdvanceDtos.VendorPaymentRequest.class);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addVendorPayment(id, request, files));
    }

    @DeleteMapping("/{id}/vendor-payments/{paymentId}")
    public AdvanceDtos.EventDetail deleteVendorPayment(
            @PathVariable String id,
            @PathVariable String paymentId) {
        return service.deleteVendorPayment(id, paymentId);
    }

    @PostMapping("/{id}/settlement")
    public AdvanceDtos.EventDetail submitSettlement(
            @PathVariable String id,
            @RequestBody(required = false) AdvanceDtos.SettlementRequest request) {
        return service.submitSettlement(id, request);
    }

    @PostMapping("/{id}/close")
    public AdvanceDtos.EventDetail close(
            @PathVariable String id,
            @RequestBody(required = false) AdvanceDtos.CloseRequest request) {
        return service.close(id, request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> uploadTooLarge(MaxUploadSizeExceededException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Each file must be 5 MB or smaller.");
        problem.setTitle("File too large");
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    public ResponseEntity<ProblemDetail> databaseError(org.springframework.dao.DataAccessException ex) {
        Throwable root = ex;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        String message = root.getMessage() == null ? "" : root.getMessage();
        if (message.contains("Invalid object name 'dbo.Advance")) {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Event Advances tables are not created yet. A database administrator must run "
                            + "tools/advances/apply-advances-schema.sql once, then refresh this page.");
            problem.setTitle("Advances setup required");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(problem);
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "The attendance database could not be queried. Check the backend log and database connection.");
        problem.setTitle("Database error");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }

    private <T> T parsePayload(String payload, Class<T> type) {
        if (payload == null || payload.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request payload is required.");
        }
        try {
            return objectMapper.readValue(payload, type);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid request payload.");
        }
    }
}
