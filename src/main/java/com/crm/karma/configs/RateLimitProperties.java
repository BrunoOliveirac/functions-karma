package com.crm.karma.configs;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@ConfigurationProperties(prefix = "karma.rate-limit")
public class RateLimitProperties {

  private List<String> trustedProxies = new ArrayList<>(List.of(
      "panel-karma",
      "127.0.0.1",
      "::1"
  ));

  public int getLoginPerMinute() {
    return 10;
  }

  public int getRegisterPerHour() {
    return 5;
  }

  public int getAuthenticatedPerMinute() {
    return 120;
  }

  public int getAnonymousPerMinute() {
    return 300;
  }

  public void setTrustedProxies(List<String> trustedProxies) {
    this.trustedProxies = trustedProxies == null
        ? new ArrayList<>()
        : new ArrayList<>(trustedProxies);
  }
}
