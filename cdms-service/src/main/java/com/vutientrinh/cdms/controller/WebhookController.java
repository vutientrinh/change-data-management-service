package com.vutientrinh.cdms.controller;

import java.time.Clock;
import java.time.Instant;
import java.util.regex.Pattern;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.vutientrinh.cdms.config.WebhookProperties;
import com.vutientrinh.cdms.dto.WebhookRequest;
import com.vutientrinh.cdms.dto.WebhookResult;
import com.vutientrinh.cdms.exception.InvalidRequestException;
import com.vutientrinh.cdms.exception.InvalidSignatureException;
import com.vutientrinh.cdms.service.RequestIngestService;
import com.vutientrinh.cdms.service.SignatureVerifier;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1/webhooks")
public class WebhookController {

  private static final Pattern EVENT_ID = Pattern.compile("[A-Za-z0-9._:-]{1,100}");

  private final SignatureVerifier signatureVerifier;
  private final RequestIngestService requestIngestService;
  private final WebhookProperties properties;
  private final JsonMapper jsonMapper;
  private final Clock clock;

  public WebhookController(SignatureVerifier signatureVerifier, RequestIngestService requestIngestService,
      WebhookProperties properties, JsonMapper jsonMapper, Clock clock) {
    this.signatureVerifier = signatureVerifier;
    this.requestIngestService = requestIngestService;
    this.properties = properties;
    this.jsonMapper = jsonMapper;
    this.clock = clock;
  }

  @PostMapping(path = "/products", consumes = MediaType.APPLICATION_JSON_VALUE)
  WebhookResult receiveProducts(
      @RequestHeader("X-Event-Id") String eventId,
      @RequestHeader(name = "X-Signature", required = false) String signature,
      @RequestBody byte[] body) {
    if (!signatureVerifier.isValid(body, signature)) {
      throw new InvalidSignatureException();
    }
    if (!EVENT_ID.matcher(eventId).matches()) {
      throw new InvalidRequestException("X-Event-Id must be 1-100 characters of [A-Za-z0-9._:-]");
    }
    WebhookRequest request = parse(body);
    validate(request);
    return requestIngestService.ingestWebhook(eventId, request);
  }

  private WebhookRequest parse(byte[] body) {
    try {
      return jsonMapper.readValue(body, WebhookRequest.class);
    } catch (JacksonException e) {
      throw new InvalidRequestException("Body is not a valid webhook payload: " + e.getOriginalMessage());
    }
  }

  private void validate(WebhookRequest request) {
    if (request.occurredAt() == null) {
      throw new InvalidRequestException("occurredAt is required");
    }
    if (request.occurredAt().isAfter(Instant.now(clock).plus(properties.maxClockSkew()))) {
      throw new InvalidRequestException("occurredAt is too far in the future");
    }
    if (request.products() == null || request.products().isEmpty()) {
      throw new InvalidRequestException("products must not be empty");
    }
    if (request.products().size() > properties.maxProducts()) {
      throw new InvalidRequestException("At most " + properties.maxProducts() + " products per event");
    }
  }
}
