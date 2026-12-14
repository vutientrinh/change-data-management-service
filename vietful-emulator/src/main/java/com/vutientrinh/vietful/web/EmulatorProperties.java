package com.vutientrinh.vietful.web;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("emulator")
public record EmulatorProperties(@DefaultValue("500") int maxPageSize, @DefaultValue Faults faults) {
  public record Faults(@DefaultValue("0") double errorRate, @DefaultValue("0") long delayMs) {
  }
}
