package com.crm.karma.configs;

import com.crm.karma.requests.CreateMemberRequest;
import com.crm.karma.requests.LoginRequest;
import com.crm.karma.requests.RegisterRequest;
import com.crm.karma.requests.UpdateMemberPasswordRequest;
import com.crm.karma.requests.UpdateProfileRequest;
import com.crm.karma.requests.UpdateSupportPasswordRequest;
import com.crm.karma.requests.UpsertSupportRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PasswordDeserializationTest {

  private static final String SPECIAL_PASSWORD = "p@ss<script>123>word";

  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    SimpleModule sanitizeModule = new SimpleModule();
    sanitizeModule.addDeserializer(String.class, new SanitizeHtmlDeserializer());

    objectMapper = JsonMapper.builder()
      .addModule(sanitizeModule)
      .build();
  }

  @Test
  void preservesAngleBracketsInPasswordsWhileSanitizingOtherFields() {
    LoginRequest login = objectMapper.readValue(
      "{\"email\":\"user@example.com\",\"password\":\"" + SPECIAL_PASSWORD + "\"}",
      LoginRequest.class
    );
    assertEquals(SPECIAL_PASSWORD, login.getPassword());

    RegisterRequest register = objectMapper.readValue(
      "{\"name\":\"<b>Bruno</b>\",\"email\":\"user@example.com\",\"password\":\"" + SPECIAL_PASSWORD + "\"}",
      RegisterRequest.class
    );
    assertEquals("Bruno", register.getName());
    assertEquals(SPECIAL_PASSWORD, register.getPassword());

    CreateMemberRequest createMember = objectMapper.readValue(
      "{\"name\":\"<i>Ana</i>\",\"email\":\"ana@example.com\",\"password\":\"" + SPECIAL_PASSWORD + "\"}",
      CreateMemberRequest.class
    );
    assertEquals("Ana", createMember.getName());
    assertEquals(SPECIAL_PASSWORD, createMember.getPassword());

    UpdateMemberPasswordRequest memberPassword = objectMapper.readValue(
      "{\"password\":\"" + SPECIAL_PASSWORD + "\"}",
      UpdateMemberPasswordRequest.class
    );
    assertEquals(SPECIAL_PASSWORD, memberPassword.getPassword());

    UpdateSupportPasswordRequest supportPassword = objectMapper.readValue(
      "{\"password\":\"" + SPECIAL_PASSWORD + "\"}",
      UpdateSupportPasswordRequest.class
    );
    assertEquals(SPECIAL_PASSWORD, supportPassword.getPassword());

    UpdateProfileRequest profile = objectMapper.readValue(
      "{\"name\":\"<b>Joao</b>\",\"password\":\"" + SPECIAL_PASSWORD + "\"}",
      UpdateProfileRequest.class
    );
    assertEquals("Joao", profile.getName());
    assertEquals(SPECIAL_PASSWORD, profile.getPassword());

    UpsertSupportRequest support = objectMapper.readValue(
      "{\"name\":\"<u>Carlos</u>\",\"password\":\"" + SPECIAL_PASSWORD + "\"}",
      UpsertSupportRequest.class
    );
    assertEquals("Carlos", support.getName());
    assertEquals(SPECIAL_PASSWORD, support.getPassword());
  }
}

