package com.vutientrinh.callback;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "callback.enabled", havingValue = "true", matchIfMissing = true)
public class CallbackRunner implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(CallbackRunner.class);

  private final CallbackProperties properties;
  private final PayloadFactory payloadFactory;
  private final WebhookSender sender;

  public CallbackRunner(CallbackProperties properties, PayloadFactory payloadFactory, WebhookSender sender) {
    this.properties = properties;
    this.payloadFactory = payloadFactory;
    this.sender = sender;
  }

  @Override
  public void run(String... args) throws Exception {
    List<WebhookEvent> plan = plan();
    log.info("Sending {} webhook events ({} redeliveries) to {} with concurrency {}", plan.size(),
        plan.size() - properties.events(), properties.targetUrl(), properties.concurrency());

    long started = System.nanoTime();
    Map<WebhookSender.Outcome, Integer> outcomes = new EnumMap<>(WebhookSender.Outcome.class);
    try (ExecutorService pool = Executors.newFixedThreadPool(properties.concurrency())) {
      List<Future<WebhookSender.Outcome>> futures = new ArrayList<>();
      for (WebhookEvent event : plan) {
        futures.add(pool.submit(() -> sender.send(event)));
      }
      for (Future<WebhookSender.Outcome> future : futures) {
        outcomes.merge(future.get(), 1, Integer::sum);
      }
    }
    long millis = (System.nanoTime() - started) / 1_000_000;
    log.info("Done in {} ms: {}", millis, outcomes);
  }

  private List<WebhookEvent> plan() {
    List<WebhookEvent> plan = new ArrayList<>();
    List<WebhookEvent> originals = new ArrayList<>();
    for (int i = 0; i < properties.events(); i++) {
      WebhookEvent event = payloadFactory.nextEvent();
      originals.add(event);
      plan.add(event);
      if (ThreadLocalRandom.current().nextDouble() < properties.duplicateRate()) {
        plan.add(originals.get(ThreadLocalRandom.current().nextInt(originals.size())));
      }
    }
    return plan;
  }
}
