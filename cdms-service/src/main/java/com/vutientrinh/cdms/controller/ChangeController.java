package com.vutientrinh.cdms.controller;

import java.time.Instant;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.vutientrinh.cdms.dto.ChangeSource;
import com.vutientrinh.cdms.exception.InvalidRequestException;
import com.vutientrinh.cdms.repository.ChangeQueryRepository;
import com.vutientrinh.cdms.repository.ChangeQueryRepository.CountRow;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1/changes")
public class ChangeController {

  public record ChangeView(long id, long productId, int version, String changeType, String source,
      Instant observedAt, Instant receivedAt, JsonNode payload) {
  }

  public record ChangeSummary(long products, List<CountRow> changes) {
  }

  private static final int MAX_LIMIT = 500;

  private final ChangeQueryRepository repository;
  private final JsonMapper jsonMapper;

  public ChangeController(ChangeQueryRepository repository, JsonMapper jsonMapper) {
    this.repository = repository;
    this.jsonMapper = jsonMapper;
  }

  @GetMapping
  List<ChangeView> latest(
      @RequestParam(required = false) Long productId,
      @RequestParam(required = false) ChangeSource source,
      @RequestParam(defaultValue = "50") int limit) {
    if (limit < 1 || limit > MAX_LIMIT) {
      throw new InvalidRequestException("limit must be between 1 and " + MAX_LIMIT);
    }
    return repository.findLatest(productId, source == null ? null : source.name(), limit).stream()
        .map(row -> new ChangeView(row.id(), row.productId(), row.version(), row.changeType(), row.source(),
            row.observedAt(), row.receivedAt(), jsonMapper.readTree(row.payloadJson())))
        .toList();
  }

  @GetMapping("/summary")
  ChangeSummary summary() {
    return new ChangeSummary(repository.countProducts(), repository.countBySourceAndType());
  }
}
