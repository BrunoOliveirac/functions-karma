package com.crm.karma.exceptions;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an input or operation violates a domain business rule.
 * Mapped to HTTP {@code 400 Bad Request}.
 */
public class BusinessRuleException extends DomainException {

  public static final String DEFAULT_CODE = "BUSINESS_RULE_VIOLATION";
  private static final String TITLE = "Business rule violation";
  private static final String TYPE_SLUG = "business-rule-violation";

  /**
   * Create a {@code 400 Bad Request} domain exception with the default error code.
   *
   * @param detail Human-readable explanation of the violated business rule
   */
  public BusinessRuleException(String detail) {
    this(detail, DEFAULT_CODE);
  }

  /**
   * Create a {@code 400 Bad Request} domain exception with a custom machine-readable code.
   *
   * @param detail Human-readable explanation of the violated business rule
   * @param code   Machine-readable error code
   */
  public BusinessRuleException(String detail, String code) {
    super(HttpStatus.BAD_REQUEST, code, TITLE, TYPE_SLUG, detail);
  }
}

