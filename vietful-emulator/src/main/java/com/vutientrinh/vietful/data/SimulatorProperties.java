package com.vutientrinh.vietful.data;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("simulator")
public record SimulatorProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("5000") long delayMs,
    @DefaultValue("5") int updatesPerTick,
    @DefaultValue("1") int insertsPerTick,
    @DefaultValue("42") long seed,
    @DefaultValue Seeder seeder) {
  public record Seeder(@DefaultValue("1000") int count, @DefaultValue("200") int batchSize) {
  }
}
