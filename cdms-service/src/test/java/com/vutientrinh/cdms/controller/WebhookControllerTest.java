package com.vutientrinh.cdms.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.vutientrinh.cdms.TestcontainersConfiguration;
import com.vutientrinh.cdms.service.SignatureVerifier;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class WebhookControllerTest {

  @LocalServerPort
  int port;

  @Autowired
  SignatureVerifier signer;

  @Autowired
  JdbcClient jdbc;

  @Autowired
  JsonMapper json;

  private final HttpClient http = HttpClient.newHttpClient();

  @BeforeEach
  void clean() {
    jdbc.sql("TRUNCATE product_changes, product_current, processed_requests").update();
  }

  @Test
  void storesProductsOfASignedEvent() throws Exception {
    HttpResponse<String> response = send("evt-1", body(Instant.now(), 1, "Red"), true);

    assertThat(response.statusCode()).isEqualTo(200);
    JsonNode result = json.readTree(response.body());
    assertThat(result.get("duplicate").asBoolean()).isFalse();
    assertThat(result.get("result").get("created").asInt()).isEqualTo(1);
    assertThat(changeCount()).isEqualTo(1);
  }

  @Test
  void redeliveredEventIsAcknowledgedButNotStoredAgain() throws Exception {
    String body = body(Instant.now(), 1, "Red");
    send("evt-2", body, true);

    HttpResponse<String> again = send("evt-2", body, true);

    assertThat(again.statusCode()).isEqualTo(200);
    assertThat(json.readTree(again.body()).get("duplicate").asBoolean()).isTrue();
    assertThat(changeCount()).isEqualTo(1);
  }

  @Test
  void concurrentRedeliveriesAreProcessedOnce() throws Exception {
    String body = body(Instant.now(), 1, "Red");
    List<CompletableFuture<HttpResponse<String>>> calls = new ArrayList<>();
    for (int i = 0; i < 10; i++) {
      calls.add(CompletableFuture.supplyAsync(() -> {
        try {
          return send("evt-concurrent", body, true);
        } catch (Exception e) {
          throw new IllegalStateException(e);
        }
      }));
    }

    long processed = 0;
    for (CompletableFuture<HttpResponse<String>> call : calls) {
      HttpResponse<String> response = call.get();
      assertThat(response.statusCode()).isEqualTo(200);
      if (!json.readTree(response.body()).get("duplicate").asBoolean()) {
        processed++;
      }
    }
    assertThat(processed).isEqualTo(1);
    assertThat(changeCount()).isEqualTo(1);
  }

  @Test
  void rejectsWrongSignature() throws Exception {
    HttpResponse<String> response = send("evt-3", body(Instant.now(), 1, "Red"), false);

    assertThat(response.statusCode()).isEqualTo(401);
    assertThat(changeCount()).isZero();
  }

  @Test
  void rejectsEventsFromTheFuture() throws Exception {
    HttpResponse<String> response = send("evt-4", body(Instant.now().plusSeconds(3600), 1, "Red"), true);

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(changeCount()).isZero();
  }

  @Test
  void rejectsMalformedBody() throws Exception {
    HttpResponse<String> response = send("evt-5", "{not json", true);

    assertThat(response.statusCode()).isEqualTo(400);
  }

  @Test
  void changesEndpointListsStoredChanges() throws Exception {
    send(UUID.randomUUID().toString(), body(Instant.now(), 42, "Red"), true);

    HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/v1/changes?productId=42")).GET().build(),
        HttpResponse.BodyHandlers.ofString());

    JsonNode changes = json.readTree(response.body());
    assertThat(changes.size()).isEqualTo(1);
    assertThat(changes.get(0).get("source").asString()).isEqualTo("WEBHOOK");
    assertThat(changes.get(0).get("payload").get("color").asString()).isEqualTo("Red");
  }

  private HttpResponse<String> send(String eventId, String body, boolean validSignature) throws Exception {
    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
    String signature = "sha256=" + (validSignature ? signer.sign(bytes) : "00" + signer.sign(bytes).substring(2));
    HttpRequest request = HttpRequest.newBuilder(uri("/api/v1/webhooks/products"))
        .header("Content-Type", "application/json")
        .header("X-Event-Id", eventId)
        .header("X-Signature", signature)
        .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
        .build();
    return http.send(request, HttpResponse.BodyHandlers.ofString());
  }

  private static String body(Instant occurredAt, long productId, String color) {
    return """
        {"occurredAt":"%s","products":[{"productId":%d,"sku":"SKU-%d","partnerSKU":"P-%d","productName":"Mug",
         "assetType":"Single","hasSerial":false,"hasExpiration":false,"color":"%s","size":"M",
         "description":"A mug","isActive":true,"units":["PCS"],
         "categories":[{"categoryCode":"HOME","categoryName":"Home"}]}]}
        """.formatted(occurredAt, productId, productId, productId, color);
  }

  private long changeCount() {
    return jdbc.sql("SELECT count(*) FROM product_changes").query(Long.class).single();
  }

  private URI uri(String path) {
    return URI.create("http://localhost:" + port + path);
  }
}
