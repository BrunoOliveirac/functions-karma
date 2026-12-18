package com.crm.karma.exceptions;

import org.springframework.http.HttpStatus;

/**
 * Base class for semantic domain exceptions mapped to RFC 7807 {@code ProblemDetail} responses
 * by {@link GlobalExceptionHandler}.
 */
public abstract class DomainException extends RuntimeException {

  private final HttpStatus status;
  private final String code;
  private final String title;
  private final String typeSlug;

  /**
   * Create a new domain exception carrying HTTP and RFC 7807 metadata.
   *
   * @param status   HTTP status associated with this failure
   * @param code     Machine-readable error code (e.g. {@code RESOURCE_NOT_FOUND})
   * @param title    Short human-readable summary for the RFC 7807 {@code title} field
   * @param typeSlug Slug appended to the base error URI for the RFC 7807 {@code type} field
   * @param detail   Human-readable explanation for the RFC 7807 {@code detail} field
   */
  protected DomainException(
    HttpStatus status,
    String code,
    String title,
    String typeSlug,
    String detail
  ) {
    super(detail);
    this.status = status;
    this.code = code;
    this.title = title;
    this.typeSlug = typeSlug;
  }

  /**
   * HTTP status mapped to this domain failure.
   *
   * @return HTTP status
   */
  public HttpStatus getStatus() {
    return status;
  }

  /**
   * Machine-readable error code included as an extension property in {@code ProblemDetail}.
   *
   * @return Error code
   */
  public String getCode() {
    return code;
  }

  /**
   * Short human-readable title for the RFC 7807 {@code title} field.
   *
   * @return Error title
   */
  public String getTitle() {
    return title;
  }

  /**
   * URI slug appended to the API error base URI for the RFC 7807 {@code type} field.
   *
   * @return Type slug
   */
  public String getTypeSlug() {
    return typeSlug;
  }
}

