package com.crm.karma.exceptions;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an authenticated actor attempts an action they are not permitted to perform.
 * Mapped to HTTP {@code 403 Forbidden}.
 */
public class ForbiddenActionException extends DomainException {

  public static final String DEFAULT_CODE = "FORBIDDEN_ACTION";
  private static final String TITLE = "Forbidden action";
  private static final String TYPE_SLUG = "forbidden-action";

  /**
   * Create a {@code 403 Forbidden} domain exception with the default error code.
   *
   * @param detail Human-readable explanation of why the action is forbidden
   */
  public ForbiddenActionException(String detail) {
    this(detail, DEFAULT_CODE);
  }

  /**
   * Create a {@code 403 Forbidden} domain exception with a custom machine-readable code.
   *
   * @param detail Human-readable explanation of why the action is forbidden
   * @param code   Machine-readable error code
   */
  public ForbiddenActionException(String detail, String code) {
    super(HttpStatus.FORBIDDEN, code, TITLE, TYPE_SLUG, detail);
  }
}

