package com.vutientrinh.cdms.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("cdms.pull")
public record PullProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("30s") Duration interval,
    @DefaultValue("500") int pageSize,
    @DefaultValue("3") int maxRetries,
    @DefaultValue("1s") Duration retryDelay,
    @DefaultValue("10000") int maxPagesPerRun) {

  public PullProperties {
    if (pageSize < 1) {
      throw new IllegalArgumentException("cdms.pull.page-size must be >= 1");
    }
    if (maxRetries < 0) {
      throw new IllegalArgumentException("cdms.pull.max-retries must be >= 0");
    }
    if (maxPagesPerRun < 1) {
      throw new IllegalArgumentException("cdms.pull.max-pages-per-run must be >= 1");
    }
  }
}
