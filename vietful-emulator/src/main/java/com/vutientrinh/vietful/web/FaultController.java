package com.vutientrinh.vietful.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/emulator/faults")
public class FaultController {
  public record FaultConfig(double errorRate, long delayMs) {
  }

  private final FaultSettings faults;

  public FaultController(FaultSettings faults) {
    this.faults = faults;
  }

  @GetMapping
  FaultConfig get() {
    return new FaultConfig(faults.errorRate(), faults.delayMs());
  }

  @PutMapping
  FaultConfig update(@RequestBody FaultConfig config) {
    faults.update(config.errorRate(), config.delayMs());
    return get();
  }
}
