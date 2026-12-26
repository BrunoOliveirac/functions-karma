package com.crm.karma.configs;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "karma.rate-limit")
public class RateLimitProperties {

  private int loginPerMinute = 10;
  private int registerPerHour = 5;
  private int refreshPerMinute = 30;
  private int authenticatedPerMinute = 120;
  private int anonymousPerMinute = 300;

  private List<String> trustedProxies = new ArrayList<>(List.of(
      "panel-karma",
      "127.0.0.1",
      "::1"
  ));

  public void setTrustedProxies(List<String> trustedProxies) {
    this.trustedProxies = trustedProxies == null
        ? new ArrayList<>()
        : new ArrayList<>(trustedProxies);
  }
}
