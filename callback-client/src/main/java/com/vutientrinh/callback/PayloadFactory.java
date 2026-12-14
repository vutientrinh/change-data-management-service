package com.vutientrinh.callback;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import org.springframework.stereotype.Component;

import net.datafaker.Faker;
import tools.jackson.databind.json.JsonMapper;

@Component
public class PayloadFactory {

  private static final List<WebhookProduct.Category> CATEGORIES = List.of(
      new WebhookProduct.Category("ELEC", "Electronics"),
      new WebhookProduct.Category("FASH", "Fashion"),
      new WebhookProduct.Category("HOME", "Home & Living"),
      new WebhookProduct.Category("SPRT", "Sports"));
  private static final List<String> SIZES = List.of("S", "M", "L", "XL");

  private final CallbackProperties properties;
  private final JsonMapper jsonMapper;
  private final Clock clock;
  private final Random random = new Random();
  private final Faker faker = new Faker(random);
  private final Map<Long, WebhookProduct> known = new HashMap<>();

  public PayloadFactory(CallbackProperties properties, JsonMapper jsonMapper, Clock clock) {
    this.properties = properties;
    this.jsonMapper = jsonMapper;
    this.clock = clock;
  }

  public synchronized WebhookEvent nextEvent() {
    Map<Long, WebhookProduct> products = new LinkedHashMap<>();
    while (products.size() < properties.productsPerEvent()) {
      long id = properties.productIdFrom()
          + (long) (random.nextDouble() * (properties.productIdTo() - properties.productIdFrom() + 1));
      products.computeIfAbsent(id, this::nextStateOf);
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("occurredAt", clock.instant().truncatedTo(ChronoUnit.MICROS));
    body.put("products", new ArrayList<>(products.values()));
    return new WebhookEvent(UUID.randomUUID().toString(), jsonMapper.writeValueAsBytes(body));
  }

  private WebhookProduct nextStateOf(long productId) {
    WebhookProduct previous = known.get(productId);
    WebhookProduct next;
    if (previous == null) {
      next = newProduct(productId);
    } else if (random.nextInt(4) == 0) {
      next = previous.withActive(!previous.isActive());
    } else {
      next = previous.withColor(faker.color().name());
    }
    known.put(productId, next);
    return next;
  }

  private WebhookProduct newProduct(long productId) {
    return new WebhookProduct(productId, "CB-SKU-" + productId, "CB-P-" + productId, faker.commerce().productName(),
        "Single", false, false, faker.color().name(), SIZES.get(random.nextInt(SIZES.size())),
        faker.lorem().sentence(6), true, List.of("PCS"), List.of(CATEGORIES.get(random.nextInt(CATEGORIES.size()))));
  }
}
