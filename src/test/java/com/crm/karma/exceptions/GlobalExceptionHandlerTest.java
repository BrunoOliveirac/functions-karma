package com.crm.karma.exceptions;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(new TestErrorController())
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Test
  void resourceNotFoundReturnsRfc7807ProblemDetailWith404() throws Exception {
    mockMvc.perform(get("/test-errors/not-found"))
      .andExpect(status().isNotFound())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.type").value(GlobalExceptionHandler.ERROR_TYPE_BASE_URI + "resource-not-found"))
      .andExpect(jsonPath("$.title").value("Resource not found"))
      .andExpect(jsonPath("$.status").value(404))
      .andExpect(jsonPath("$.detail").value("Project not found!"))
      .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
      .andExpect(jsonPath("$.timestamp").value(notNullValue()));
  }

  @Test
  void businessRuleViolationReturns400ProblemDetail() throws Exception {
    mockMvc.perform(get("/test-errors/business-rule"))
      .andExpect(status().isBadRequest())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.type").value(GlobalExceptionHandler.ERROR_TYPE_BASE_URI + "business-rule-violation"))
      .andExpect(jsonPath("$.title").value("Business rule violation"))
      .andExpect(jsonPath("$.status").value(400))
      .andExpect(jsonPath("$.detail").value("Client ID is required!"))
      .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));
  }

  @Test
  void forbiddenActionReturns403ProblemDetail() throws Exception {
    mockMvc.perform(get("/test-errors/forbidden"))
      .andExpect(status().isForbidden())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.type").value(GlobalExceptionHandler.ERROR_TYPE_BASE_URI + "forbidden-action"))
      .andExpect(jsonPath("$.title").value("Forbidden action"))
      .andExpect(jsonPath("$.status").value(403))
      .andExpect(jsonPath("$.detail").value("Only support users can accept tickets"))
      .andExpect(jsonPath("$.code").value("FORBIDDEN_ACTION"));
  }

  @Test
  void conflictReturns409ProblemDetailWithCustomCode() throws Exception {
    mockMvc.perform(get("/test-errors/conflict"))
      .andExpect(status().isConflict())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.type").value(GlobalExceptionHandler.ERROR_TYPE_BASE_URI + "conflict"))
      .andExpect(jsonPath("$.title").value("Conflict"))
      .andExpect(jsonPath("$.status").value(409))
      .andExpect(jsonPath("$.detail").value("E-mail already exists!"))
      .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
  }

  @Test
  void validationErrorsReturn400WithStructuredFieldErrors() throws Exception {
    mockMvc.perform(post("/test-errors/validate")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"name\":\"\",\"email\":\"not-an-email\"}"))
      .andExpect(status().isBadRequest())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.status").value(400))
      .andExpect(jsonPath("$.title").value("Validation failed"))
      .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
      .andExpect(jsonPath("$.errors[*].field", hasItem("name")))
      .andExpect(jsonPath("$.errors[*].field", hasItem("email")));
  }

  @Test
  void malformedJsonReturns400WithoutExposingParserInternals() throws Exception {
    mockMvc.perform(post("/test-errors/validate")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{invalid-json"))
      .andExpect(status().isBadRequest())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.status").value(400))
      .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
      .andExpect(jsonPath("$.detail").value("Malformed JSON request."));
  }

  @Test
  void accessDeniedReturns403InsteadOf500() throws Exception {
    mockMvc.perform(get("/test-errors/access-denied"))
      .andExpect(status().isForbidden())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.status").value(403))
      .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
  }

  @Test
  void legacyResponseStatusExceptionIsEnrichedAsProblemDetail() throws Exception {
    mockMvc.perform(get("/test-errors/legacy-status"))
      .andExpect(status().isUnauthorized())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.status").value(401))
      .andExpect(jsonPath("$.detail").value("E-mail or password are incorrect!"))
      .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
      .andExpect(jsonPath("$.timestamp").value(notNullValue()));
  }

  @Test
  void unexpectedExceptionReturns500WithoutLeakingInternalDetailsOrStacktrace() throws Exception {
    mockMvc.perform(get("/test-errors/unexpected"))
      .andExpect(status().isInternalServerError())
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
      .andExpect(jsonPath("$.type").value(GlobalExceptionHandler.ERROR_TYPE_BASE_URI + "internal-error"))
      .andExpect(jsonPath("$.title").value("Internal server error"))
      .andExpect(jsonPath("$.status").value(500))
      .andExpect(jsonPath("$.detail").value(GlobalExceptionHandler.INTERNAL_ERROR_DETAIL))
      .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
      .andExpect(content().string(not(containsString("jdbc:postgresql"))))
      .andExpect(content().string(not(containsString("NullPointerException"))))
      .andExpect(content().string(not(containsString("stackTrace"))));
  }

  private record SamplePayload(
    @NotBlank String name,
    @Email String email
  ) {
  }

  @RestController
  @RequestMapping("/test-errors")
  private static class TestErrorController {

    @GetMapping("/not-found")
    public void notFound() {
      throw new ResourceNotFoundException("Project not found!");
    }

    @GetMapping("/business-rule")
    public void businessRule() {
      throw new BusinessRuleException("Client ID is required!");
    }

    @GetMapping("/forbidden")
    public void forbidden() {
      throw new ForbiddenActionException("Only support users can accept tickets");
    }

    @GetMapping("/conflict")
    public void conflict() {
      throw new ConflictException("E-mail already exists!", "EMAIL_ALREADY_EXISTS");
    }

    @PostMapping("/validate")
    public void validate(@Valid @RequestBody SamplePayload payload) {
    }

    @GetMapping("/access-denied")
    public void accessDenied() {
      throw new AccessDeniedException("Forbidden by @PreAuthorize");
    }

    @GetMapping("/legacy-status")
    public void legacyStatus() {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail or password are incorrect!");
    }

    @GetMapping("/unexpected")
    public void unexpected() {
      throw new RuntimeException("jdbc:postgresql://internal-host/karma_prod: password auth failed");
    }
  }
}

