package com.vutientrinh.callback;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("callback")
public record CallbackProperties(
    @DefaultValue("true") boolean enabled,
    String targetUrl,
    String secret,
    @DefaultValue("200") int events,
    @DefaultValue("5") int productsPerEvent,
    @DefaultValue("8") int concurrency,
    @DefaultValue("0.1") double duplicateRate,
    @DefaultValue("1000001") long productIdFrom,
    @DefaultValue("1000500") long productIdTo,
    @DefaultValue("5") int maxRetries,
    @DefaultValue("500ms") Duration retryDelay,
    @DefaultValue("10s") Duration requestTimeout) {

  public CallbackProperties {
    if (secret == null || secret.isBlank()) {
      throw new IllegalArgumentException("callback.secret must be set");
    }
    if (productIdTo < productIdFrom) {
      throw new IllegalArgumentException("callback.product-id-to must be >= callback.product-id-from");
    }
    if (duplicateRate < 0 || duplicateRate > 1) {
      throw new IllegalArgumentException("callback.duplicate-rate must be between 0 and 1");
    }
  }
}
