package com.vutientrinh.callback;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

@Component
public class WebhookSender {

  public enum Outcome {
    ACCEPTED, DUPLICATE, REJECTED, FAILED
  }

  private static final Logger log = LoggerFactory.getLogger(WebhookSender.class);

  private final HttpClient httpClient;
  private final CallbackProperties properties;
  private final WebhookSigner signer;
  private final JsonMapper jsonMapper;

  public WebhookSender(CallbackProperties properties, WebhookSigner signer, JsonMapper jsonMapper) {
    this.properties = properties;
    this.signer = signer;
    this.jsonMapper = jsonMapper;
    this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  }

  public Outcome send(WebhookEvent event) {
    HttpRequest request = HttpRequest.newBuilder(URI.create(properties.targetUrl()))
        .timeout(properties.requestTimeout())
        .header("Content-Type", "application/json")
        .header("X-Event-Id", event.eventId())
        .header("X-Signature", signer.signatureHeader(event.body()))
        .POST(HttpRequest.BodyPublishers.ofByteArray(event.body()))
        .build();

    Duration delay = properties.retryDelay();
    for (int attempt = 0; attempt <= properties.maxRetries(); attempt++) {
      if (attempt > 0) {
        sleep(delay);
        delay = delay.multipliedBy(2);
      }
      try {
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status == 200) {
          boolean duplicate = jsonMapper.readTree(response.body()).path("duplicate").asBoolean(false);
          return duplicate ? Outcome.DUPLICATE : Outcome.ACCEPTED;
        }
        if (status < 500) {
          log.warn("Event {} rejected with {}: {}", event.eventId(), status, response.body());
          return Outcome.REJECTED;
        }
        log.info("Event {} got {}, attempt {}/{}", event.eventId(), status, attempt + 1, properties.maxRetries() + 1);
      } catch (IOException e) {
        log.info("Event {} failed ({}), attempt {}/{}", event.eventId(), e.getClass().getSimpleName(), attempt + 1,
            properties.maxRetries() + 1);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return Outcome.FAILED;
      }
    }
    log.warn("Event {} given up after {} attempts", event.eventId(), properties.maxRetries() + 1);
    return Outcome.FAILED;
  }

  private static void sleep(Duration duration) {
    try {
      Thread.sleep(duration);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
