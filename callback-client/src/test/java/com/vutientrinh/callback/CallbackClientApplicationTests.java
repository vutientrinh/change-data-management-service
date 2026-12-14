package com.vutientrinh.callback;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(properties = { "callback.enabled=false", "callback.secret=test-secret",
    "callback.products-per-event=3", "callback.product-id-from=10", "callback.product-id-to=12" })
class CallbackClientApplicationTests {

  @Autowired
  PayloadFactory payloadFactory;

  @Autowired
  WebhookSigner signer;

  @Autowired
  JsonMapper json;

  @Test
  void eventsCarryDistinctProductsInTheConfiguredRange() {
    WebhookEvent event = payloadFactory.nextEvent();

    JsonNode body = json.readTree(event.body());
    assertThat(body.get("occurredAt").asString()).isNotBlank();
    assertThat(body.get("products").size()).isEqualTo(3);
    body.get("products").forEach(p -> assertThat(p.get("productId").asLong()).isBetween(10L, 12L));
    assertThat(body.get("products").get(0).has("partnerSKU")).isTrue();
  }

  @Test
  void signatureIsHmacSha256OfTheBody() {
    String header = signer.signatureHeader("hello".getBytes(StandardCharsets.UTF_8));

    assertThat(header).isEqualTo("sha256=bcc889a40667cab715e1dc22ad280692cf4bf1c3a280eeeca60d8dbcd8e4b993");
  }
}
