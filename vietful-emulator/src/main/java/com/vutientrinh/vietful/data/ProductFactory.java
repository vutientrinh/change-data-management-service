package com.vutientrinh.vietful.data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;

import com.vutientrinh.vietful.product.Product;
import com.vutientrinh.vietful.product.ProductCategory;
import com.vutientrinh.vietful.product.ProductData;
import com.vutientrinh.vietful.product.ProductUnit;

import net.datafaker.Faker;

@Component
public class ProductFactory {
  private static final List<ProductCategory> CATEGORIES = List.of(
      new ProductCategory("ELEC", "Electronics"),
      new ProductCategory("FASH", "Fashion"),
      new ProductCategory("HOME", "Home & Living"),
      new ProductCategory("BEAU", "Beauty"),
      new ProductCategory("SPRT", "Sports"),
      new ProductCategory("TOYS", "Toys"),
      new ProductCategory("FOOD", "Food & Beverage"),
      new ProductCategory("BOOK", "Books"));
  private static final List<String> SIZES = List.of("XS", "S", "M", "L", "XL", "XXL", "Free size");

  public enum Mutation {
    PRODUCT_NAME, COLOR, SIZE, DESCRIPTION, SELLING_PRICE, CATEGORIES, ACTIVE_FLAG
  }

  private final Random random;
  private final Faker faker;

  public ProductFactory(SimulatorProperties properties) {
    this.random = new Random(properties.seed());
    this.faker = new Faker(Locale.ENGLISH, random);
  }

  public synchronized ProductData newProduct() {
    String sku = "SKU-" + randomDigits();
    String partnerSku = "PSKU-" + randomDigits();
    double cost = round2(faker.number().randomDouble(2, 1, 500));
    List<ProductUnit> units = new ArrayList<>();
    units.add(new ProductUnit("PCS", "Piece", 1, true,
        round2(faker.number().randomDouble(2, 50, 5000)),
        round2(faker.number().randomDouble(2, 1, 60)),
        round2(faker.number().randomDouble(2, 1, 60)),
        round2(faker.number().randomDouble(2, 1, 60)),
        cost, round2(cost * (1.2 + random.nextDouble()))));
    if (random.nextInt(3) == 0) {
      int perBox = 6 + random.nextInt(19);
      units.add(new ProductUnit("BOX", "Box", perBox, false, null, null, null, null,
          round2(cost * perBox), round2(cost * perBox * 1.3)));
    }
    return new ProductData(sku, partnerSku, faker.commerce().productName(), "Single",
        random.nextInt(5) == 0, random.nextInt(4) == 0,
        faker.color().name(), SIZES.get(random.nextInt(SIZES.size())), faker.lorem().sentence(8),
        units, randomCategories());
  }

  public synchronized Mutation mutate(Product product, Instant now) {
    Mutation mutation = Mutation.values()[random.nextInt(Mutation.values().length)];
    switch (mutation) {
      case PRODUCT_NAME -> product.changeProductName(different(product.getProductName(),
          () -> faker.commerce().productName()), now);
      case COLOR -> product.changeColor(different(product.getColor(), () -> faker.color().name()), now);
      case SIZE -> product.changeSize(different(product.getSize(),
          () -> SIZES.get(random.nextInt(SIZES.size()))), now);
      case DESCRIPTION -> product.changeDescription(different(product.getDescription(),
          () -> faker.lorem().sentence(8)), now);
      case SELLING_PRICE -> changePrice(product, now);
      case CATEGORIES -> product.replaceCategories(different(product.getCategories(), this::randomCategories), now);
      case ACTIVE_FLAG -> {
        if (product.isActive()) {
          product.deactivate(now);
        } else {
          product.activate(now);
        }
      }
    }
    return mutation;
  }

  private void changePrice(Product product, Instant now) {
    ProductUnit base = product.getUnits().stream().filter(ProductUnit::isBaseUnit).findFirst()
        .orElse(product.getUnits().get(0));
    double old = base.sellingPrice() == null ? 10.0 : base.sellingPrice();
    double factor = random.nextBoolean() ? 1.05 + random.nextDouble() * 0.2 : 0.75 + random.nextDouble() * 0.2;
    product.changeSellingPrice(base.unitCode(), round2(old * factor), now);
  }

  private List<ProductCategory> randomCategories() {
    List<ProductCategory> pool = new ArrayList<>(CATEGORIES);
    Collections.shuffle(pool, random);
    return pool.subList(0, 1 + random.nextInt(2)).stream()
        .sorted(Comparator.comparing(ProductCategory::categoryCode))
        .toList();
  }

  private static <T> T different(T current, Supplier<T> generator) {
    for (int i = 0; i < 20; i++) {
      T candidate = generator.get();
      if (!candidate.equals(current)) {
        return candidate;
      }
    }
    throw new IllegalStateException("Could not generate a value different from " + current);
  }

  private static String randomDigits() {
    return String.format("%012d", ThreadLocalRandom.current().nextLong(1_000_000_000_000L));
  }

  private static double round2(double value) {
    return Math.round(value * 100.0) / 100.0;
  }
}
