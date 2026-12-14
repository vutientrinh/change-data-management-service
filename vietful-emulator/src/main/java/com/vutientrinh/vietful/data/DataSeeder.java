package com.vutientrinh.vietful.data;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.vutientrinh.vietful.product.Product;
import com.vutientrinh.vietful.product.ProductRepository;

@Component
public class DataSeeder implements ApplicationRunner {
  private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

  private final ProductRepository repository;
  private final ProductFactory factory;
  private final SimulatorProperties properties;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  public DataSeeder(ProductRepository repository, ProductFactory factory, SimulatorProperties properties,
      TransactionTemplate transactionTemplate, Clock clock) {
    this.repository = repository;
    this.factory = factory;
    this.properties = properties;
    this.transactionTemplate = transactionTemplate;
    this.clock = clock;
  }

  @Override
  public void run(ApplicationArguments args) {
    long existing = repository.count();
    if (existing > 0) {
      log.info("Catalogue already has {} products, seeding skipped", existing);
      return;
    }
    int total = properties.seeder().count();
    int batchSize = Math.max(1, properties.seeder().batchSize());
    for (int done = 0; done < total; done += batchSize) {
      int size = Math.min(batchSize, total - done);
      transactionTemplate.executeWithoutResult(status -> {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        List<Product> batch = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
          batch.add(new Product(factory.newProduct(), now));
        }
        repository.saveAll(batch);
      });
    }
    log.info("Seeded {} products", total);
  }
}
