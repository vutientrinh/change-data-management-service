package com.vutientrinh.vietful.product;

import java.util.List;

public record ProductData(
    String sku,
    String partnerSku,
    String productName,
    String assetType,
    boolean hasSerial,
    boolean hasExpiration,
    String color,
    String size,
    String description,
    List<ProductUnit> units,
    List<ProductCategory> categories) {
  public ProductData {
    units = units == null ? List.of() : List.copyOf(units);
    categories = categories == null ? List.of() : List.copyOf(categories);
  }
}
