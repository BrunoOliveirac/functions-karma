package com.crm.karma.responses;

import com.crm.karma.enums.UserType;
import com.crm.karma.models.User;

import java.util.UUID;

public record ChatContactResponse(
  UUID id,
  String name,
  String email,
  String avatar,
  UserType type
) {
  public static ChatContactResponse from(User user) {
    return new ChatContactResponse(
      user.getId(),
      user.getName(),
      user.getEmail(),
      user.getAvatar(),
      user.getType()
    );
  }
}

