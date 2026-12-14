package com.vutientrinh.cdms.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("cdms.webhook")
public record WebhookProperties(
    String secret,
    @DefaultValue("1000") int maxProducts,
    @DefaultValue("5m") Duration maxClockSkew) {

  public WebhookProperties {
    if (secret == null || secret.isBlank()) {
      throw new IllegalArgumentException("cdms.webhook.secret must be set");
    }
  }
}
