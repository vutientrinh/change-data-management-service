package com.vutientrinh.cdms.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vutientrinh.cdms.dto.ChangeSource;
import com.vutientrinh.cdms.dto.IncomingProduct;
import com.vutientrinh.cdms.dto.IngestResult;
import com.vutientrinh.cdms.dto.WebhookRequest;
import com.vutientrinh.cdms.dto.WebhookResult;
import com.vutientrinh.cdms.repository.RequestLogRepository;

@Service
public class RequestIngestService {

  private static final Logger log = LoggerFactory.getLogger(RequestIngestService.class);

  private final RequestLogRepository requestLog;
  private final IngestService ingestService;

  public RequestIngestService(RequestLogRepository requestLog, IngestService ingestService) {
    this.requestLog = requestLog;
    this.ingestService = ingestService;
  }

  @Transactional
  public WebhookResult ingestWebhook(String eventId, WebhookRequest request) {
    if (!requestLog.register("webhook:" + eventId, ChangeSource.WEBHOOK.name())) {
      log.info("Webhook event {} already processed, ignored", eventId);
      return new WebhookResult(eventId, true, IngestResult.empty());
    }
    List<IncomingProduct> items = request.products().stream()
        .map(product -> new IncomingProduct(product, request.occurredAt()))
        .toList();
    IngestResult result = ingestService.ingest(items, ChangeSource.WEBHOOK);
    return new WebhookResult(eventId, false, result);
  }
}
