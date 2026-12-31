package com.attendance.management.exception;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(InvalidFilterException.class)
    public ResponseEntity<ProblemDetail> handleInvalidFilter(InvalidFilterException ex) {
        return response(HttpStatus.BAD_REQUEST, "Invalid filter", ex.getMessage());
    }

    @ExceptionHandler(DuplicateVendorBankAccountException.class)
    public ResponseEntity<ProblemDetail> handleDuplicateVendorBankAccount(
            DuplicateVendorBankAccountException ex) {
        ResponseEntity<ProblemDetail> result =
                response(HttpStatus.BAD_REQUEST, "Invalid filter", ex.getMessage());
        ProblemDetail problem = result.getBody();
        if (problem != null) {
            problem.setProperty("existingVendorId", ex.existingVendorId());
            problem.setProperty("existingVendorCode", ex.existingVendorCode());
            problem.setProperty("existingVendorName", ex.existingVendorName());
        }
        return result;
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleInvalidCredentials(InvalidCredentialsException ex) {
        return response(HttpStatus.UNAUTHORIZED, "Sign-in failed", ex.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleResourceNotFound(ResourceNotFoundException ex) {
        return response(HttpStatus.NOT_FOUND, "Not found", ex.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ProblemDetail> handleForbidden(ForbiddenException ex) {
        return response(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage());
    }

    @ExceptionHandler(AttendanceConflictException.class)
    public ResponseEntity<ProblemDetail> handleAttendanceConflict(AttendanceConflictException ex) {
        return response(HttpStatus.CONFLICT, "Attendance conflict", ex.getMessage());
    }

    @ExceptionHandler(AuthenticationConfigurationException.class)
    public ResponseEntity<ProblemDetail> handleAuthenticationConfiguration(
            AuthenticationConfigurationException ex) {
        return response(HttpStatus.SERVICE_UNAVAILABLE,
                "Authentication not configured", ex.getMessage());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ProblemDetail> handleParameterValidation(HandlerMethodValidationException ex) {
        return response(HttpStatus.BAD_REQUEST, "Invalid request",
                "One or more query parameters are outside the allowed range.");
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex) {
        String detail = ex.getConstraintViolations().stream()
                .findFirst()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .orElse("One or more query parameters are invalid.");
        return response(HttpStatus.BAD_REQUEST, "Invalid request", detail);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return response(HttpStatus.BAD_REQUEST, "Invalid parameter",
                "Parameter '" + ex.getName() + "' has an invalid value. Dates must use yyyy-MM-dd.");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemDetail> handleMissingParameter(MissingServletRequestParameterException ex) {
        return response(HttpStatus.BAD_REQUEST, "Missing parameter",
                "Required parameter '" + ex.getParameterName() + "' is missing.");
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDatabase(DataAccessException ex) {
        log.error("Database query failed", ex);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Database error",
                "The attendance database could not be queried. Check the backend log and database connection.");
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ProblemDetail> handleNotFound(Exception ex) {
        return response(HttpStatus.NOT_FOUND, "Not found",
                "The requested API endpoint does not exist.");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String detail = ex.getReason() == null || ex.getReason().isBlank()
                ? "The request could not be completed."
                : ex.getReason();
        return response(status, status.getReasonPhrase(), detail);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("Unexpected API error", ex);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error",
                "The server could not complete the request.");
    }

    private ResponseEntity<ProblemDetail> response(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("https://attendance.local/problems/" + status.value()));
        return ResponseEntity.status(status).body(problem);
    }
}
