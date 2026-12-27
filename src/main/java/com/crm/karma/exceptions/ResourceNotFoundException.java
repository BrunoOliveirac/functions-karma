package com.crm.karma.exceptions;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested domain resource does not exist or is not accessible to the caller.
 * Mapped to HTTP {@code 404 Not Found}.
 */
public class ResourceNotFoundException extends DomainException {

  public static final String DEFAULT_CODE = "RESOURCE_NOT_FOUND";
  private static final String TITLE = "Resource not found";
  private static final String TYPE_SLUG = "resource-not-found";

  /**
   * Create a {@code 404 Not Found} domain exception with the default error code.
   *
   * @param detail Human-readable explanation of the missing resource
   */
  public ResourceNotFoundException(String detail) {
    this(detail, DEFAULT_CODE);
  }

  /**
   * Create a {@code 404 Not Found} domain exception with a custom machine-readable code.
   *
   * @param detail Human-readable explanation of the missing resource
   * @param code   Machine-readable error code
   */
  public ResourceNotFoundException(String detail, String code) {
    super(HttpStatus.NOT_FOUND, code, TITLE, TYPE_SLUG, detail);
  }
}

