package com.crm.karma.exceptions;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an operation conflicts with the current state of a resource
 * (for example, duplicate unique fields or invalid state machine transitions).
 * Mapped to HTTP {@code 409 Conflict}.
 */
public class ConflictException extends DomainException {

  public static final String DEFAULT_CODE = "CONFLICT";
  private static final String TITLE = "Conflict";
  private static final String TYPE_SLUG = "conflict";

  /**
   * Create a {@code 409 Conflict} domain exception with the default error code.
   *
   * @param detail Human-readable explanation of the conflict
   */
  public ConflictException(String detail) {
    this(detail, DEFAULT_CODE);
  }

  /**
   * Create a {@code 409 Conflict} domain exception with a custom machine-readable code.
   *
   * @param detail Human-readable explanation of the conflict
   * @param code   Machine-readable error code (e.g. {@code EMAIL_ALREADY_EXISTS})
   */
  public ConflictException(String detail, String code) {
    super(HttpStatus.CONFLICT, code, TITLE, TYPE_SLUG, detail);
  }
}

