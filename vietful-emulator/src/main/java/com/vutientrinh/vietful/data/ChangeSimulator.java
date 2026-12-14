package com.vutientrinh.vietful.data;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.vutientrinh.vietful.product.Product;
import com.vutientrinh.vietful.product.ProductRepository;

@Component
@ConditionalOnProperty(name = "simulator.enabled", havingValue = "true", matchIfMissing = true)
public class ChangeSimulator {
  private static final Logger log = LoggerFactory.getLogger(ChangeSimulator.class);

  private final ProductRepository repository;
  private final ProductFactory factory;
  private final SimulatorProperties properties;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  public ChangeSimulator(ProductRepository repository, ProductFactory factory, SimulatorProperties properties,
      TransactionTemplate transactionTemplate, Clock clock) {
    this.repository = repository;
    this.factory = factory;
    this.properties = properties;
    this.transactionTemplate = transactionTemplate;
    this.clock = clock;
  }

  @Scheduled(initialDelayString = "${simulator.delay-ms:5000}", fixedDelayString = "${simulator.delay-ms:5000}")
  public void tick() {
    try {
      transactionTemplate.executeWithoutResult(status -> applyChanges());
    } catch (DataIntegrityViolationException e) {
      log.warn("Simulator tick rolled back: {}", e.getMostSpecificCause().getMessage());
    }
  }

  private void applyChanges() {
    Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
    Map<ProductFactory.Mutation, Integer> stats = new EnumMap<>(ProductFactory.Mutation.class);

    List<Long> ids = repository.findRandomIds(properties.updatesPerTick());
    for (Product product : repository.findAllById(ids)) {
      stats.merge(factory.mutate(product, now), 1, Integer::sum);
    }
    for (int i = 0; i < properties.insertsPerTick(); i++) {
      repository.save(new Product(factory.newProduct(), now));
    }
    repository.flush();
    log.info("Simulator tick: {} updated {}, {} created", ids.size(), stats, properties.insertsPerTick());
  }
}
