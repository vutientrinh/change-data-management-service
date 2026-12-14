package com.vutientrinh.cdms.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vutientrinh.cdms.dto.PullRunResult;
import com.vutientrinh.cdms.repository.PullCheckpointRepository.Checkpoint;
import com.vutientrinh.cdms.service.PullService;

@RestController
@RequestMapping("/api/v1/pull")
public class PullController {

  private final PullService pullService;

  public PullController(PullService pullService) {
    this.pullService = pullService;
  }

  @PostMapping("/trigger")
  PullRunResult trigger() {
    return pullService.runOnce();
  }

  @GetMapping("/status")
  Checkpoint status() {
    return pullService.status();
  }
}
