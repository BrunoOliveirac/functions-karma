package com.crm.karma.exceptions;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Global REST exception handler producing RFC 7807 {@link ProblemDetail} responses
 * ({@code application/problem+json}) across all HTTP endpoints.
 *
 * <p>Domain exceptions are mapped to their semantic HTTP status and error code.
 * Framework validation and deserialization errors are normalized with structured field details.
 * Unexpected exceptions are logged internally and never expose stack traces or internal messages.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  public static final String ERROR_TYPE_BASE_URI = "https://api.karma.com/errors/";
  public static final String INTERNAL_ERROR_DETAIL = "An unexpected internal error occurred.";

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  /**
   * Represents a single validation error bound to a request field or object.
   *
   * @param field   Name of the invalid field (or object name for class-level constraints)
   * @param message Human-readable validation failure description
   */
  public record FieldValidationError(String field, String message) {
  }

  /**
   * Handle semantic domain exceptions ({@code 400}, {@code 403}, {@code 404}, {@code 409}).
   *
   * @param ex Domain exception carrying status, title, type slug, code, and detail
   * @return RFC 7807 {@link ProblemDetail} response
   */
  @ExceptionHandler(DomainException.class)
  public ResponseEntity<ProblemDetail> handleDomainException(DomainException ex) {
    ProblemDetail problemDetail = buildProblemDetail(
      ex.getStatus(),
      ex.getTitle(),
      ex.getMessage(),
      ex.getTypeSlug(),
      ex.getCode()
    );

    return ResponseEntity.status(ex.getStatus()).body(problemDetail);
  }

  /**
   * Handle Jakarta Bean Validation errors from {@code @Validated} query/path parameters.
   *
   * @param ex Constraint violation exception
   * @return {@code 400 Bad Request} {@link ProblemDetail} including structured {@code errors}
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex) {
    List<FieldValidationError> errors = ex.getConstraintViolations().stream()
      .map(violation -> new FieldValidationError(
        violation.getPropertyPath().toString(),
        violation.getMessage()
      ))
      .toList();

    ProblemDetail problemDetail = buildProblemDetail(
      HttpStatus.BAD_REQUEST,
      "Validation failed",
      "One or more fields are invalid.",
      "validation-error",
      "VALIDATION_ERROR"
    );
    problemDetail.setProperty("errors", errors);

    return ResponseEntity.badRequest().body(problemDetail);
  }

  /**
   * Handle invalid argument errors thrown by validators or utility helpers.
   *
   * @param ex Illegal argument exception
   * @return {@code 400 Bad Request} {@link ProblemDetail}
   */
  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ProblemDetail> handleIllegalArgument(IllegalArgumentException ex) {
    String detail = (ex.getMessage() != null && !ex.getMessage().isBlank())
      ? ex.getMessage()
      : "Invalid request argument.";

    ProblemDetail problemDetail = buildProblemDetail(
      HttpStatus.BAD_REQUEST,
      "Invalid argument",
      detail,
      "invalid-argument",
      "INVALID_ARGUMENT"
    );

    return ResponseEntity.badRequest().body(problemDetail);
  }

  /**
   * Handle Spring Security authorization denials (e.g. {@code @PreAuthorize} failures)
   * so they are not intercepted by the generic {@link Exception} handler.
   *
   * @param ex Access denied exception
   * @return {@code 403 Forbidden} {@link ProblemDetail}
   */
  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
    ProblemDetail problemDetail = buildProblemDetail(
      HttpStatus.FORBIDDEN,
      "Access denied",
      "You do not have permission to access this resource.",
      "access-denied",
      "ACCESS_DENIED"
    );

    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problemDetail);
  }

  /**
   * Handle Spring Security authentication failures so they return {@code 401 Unauthorized}
   * instead of falling through to the generic {@code 500} handler.
   *
   * @param ex Authentication exception
   * @return {@code 401 Unauthorized} {@link ProblemDetail}
   */
  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException ex) {
    ProblemDetail problemDetail = buildProblemDetail(
      HttpStatus.UNAUTHORIZED,
      "Unauthorized",
      "Authentication is required to access this resource.",
      "unauthorized",
      "UNAUTHORIZED"
    );

    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(problemDetail);
  }

  /**
   * Catch-all handler for unexpected server errors.
   * Logs the full stack trace server-side and returns a generic RFC 7807 payload
   * without leaking internal details or stack traces to the client.
   *
   * @param ex Unexpected exception
   * @return {@code 500 Internal Server Error} {@link ProblemDetail}
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnexpectedException(Exception ex) {
    log.error("Unhandled exception while processing request", ex);

    ProblemDetail problemDetail = buildProblemDetail(
      HttpStatus.INTERNAL_SERVER_ERROR,
      "Internal server error",
      INTERNAL_ERROR_DETAIL,
      "internal-error",
      "INTERNAL_ERROR"
    );

    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problemDetail);
  }

  /**
   * Handle {@code @Valid} request body validation failures with a structured {@code errors} list.
   */
  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
    MethodArgumentNotValidException ex,
    HttpHeaders headers,
    HttpStatusCode status,
    WebRequest request
  ) {
    List<FieldValidationError> errors = extractValidationErrors(ex);

    ProblemDetail problemDetail = buildProblemDetail(
      HttpStatus.BAD_REQUEST,
      "Validation failed",
      "One or more fields are invalid.",
      "validation-error",
      "VALIDATION_ERROR"
    );
    problemDetail.setProperty("errors", errors);

    return handleExceptionInternal(ex, problemDetail, headers, HttpStatus.BAD_REQUEST, request);
  }

  /**
   * Handle unreadable or malformed JSON payloads without exposing internal parser details.
   */
  @Override
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
    HttpMessageNotReadableException ex,
    HttpHeaders headers,
    HttpStatusCode status,
    WebRequest request
  ) {
    ProblemDetail problemDetail = buildProblemDetail(
      HttpStatus.BAD_REQUEST,
      "Malformed request",
      "Malformed JSON request.",
      "malformed-request",
      "MALFORMED_REQUEST"
    );

    return handleExceptionInternal(ex, problemDetail, headers, HttpStatus.BAD_REQUEST, request);
  }

  /**
   * Enrich {@link ErrorResponseException} responses (including legacy {@code ResponseStatusException})
   * with consistent {@code type}, {@code code}, and {@code timestamp} properties.
   */
  @Override
  protected ResponseEntity<Object> handleErrorResponseException(
    ErrorResponseException ex,
    HttpHeaders headers,
    HttpStatusCode status,
    WebRequest request
  ) {
    ProblemDetail problemDetail = ex.getBody();
    HttpStatus resolvedStatus = HttpStatus.resolve(status.value());
    String code = resolvedStatus != null ? resolvedStatus.name() : "HTTP_" + status.value();
    String slug = code.toLowerCase(Locale.ROOT).replace('_', '-');

    URI currentType = problemDetail.getType();

    if (currentType == null || "about:blank".equals(currentType.toString())) {
      problemDetail.setType(URI.create(ERROR_TYPE_BASE_URI + slug));
    }

    if (problemDetail.getProperties() == null || !problemDetail.getProperties().containsKey("code")) {
      problemDetail.setProperty("code", code);
    }

    problemDetail.setProperty("timestamp", Instant.now());

    return handleExceptionInternal(ex, problemDetail, headers, status, request);
  }

  private ProblemDetail buildProblemDetail(
    HttpStatus status,
    String title,
    String detail,
    String typeSlug,
    String code
  ) {
    ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
    problemDetail.setTitle(title);
    problemDetail.setType(URI.create(ERROR_TYPE_BASE_URI + typeSlug));
    problemDetail.setProperty("code", code);
    problemDetail.setProperty("timestamp", Instant.now());
    return problemDetail;
  }

  private List<FieldValidationError> extractValidationErrors(MethodArgumentNotValidException ex) {
    List<FieldValidationError> errors = new ArrayList<>();

    for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
      String message = fieldError.getDefaultMessage() != null
        ? fieldError.getDefaultMessage()
        : "Invalid value";
      errors.add(new FieldValidationError(fieldError.getField(), message));
    }

    for (ObjectError globalError : ex.getBindingResult().getGlobalErrors()) {
      String message = globalError.getDefaultMessage() != null
        ? globalError.getDefaultMessage()
        : "Invalid value";
      errors.add(new FieldValidationError(globalError.getObjectName(), message));
    }

    return errors;
  }
}
