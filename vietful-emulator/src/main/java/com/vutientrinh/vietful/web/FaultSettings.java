package com.vutientrinh.vietful.web;

import org.springframework.stereotype.Component;

@Component
public class FaultSettings {
  private volatile double errorRate;
  private volatile long delayMs;

  public FaultSettings(EmulatorProperties properties) {
    update(properties.faults().errorRate(), properties.faults().delayMs());
  }

  public void update(double errorRate, long delayMs) {
    if (errorRate < 0 || errorRate > 1) {
      throw ApiException.badRequest("INVALID_FAULT", "errorRate must be between 0 and 1");
    }
    if (delayMs < 0 || delayMs > 60_000) {
      throw ApiException.badRequest("INVALID_FAULT", "delayMs must be between 0 and 60000");
    }
    this.errorRate = errorRate;
    this.delayMs = delayMs;
  }

  public double errorRate() {
    return errorRate;
  }

  public long delayMs() {
    return delayMs;
  }
}
