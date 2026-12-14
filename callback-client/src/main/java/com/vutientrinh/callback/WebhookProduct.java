package com.vutientrinh.callback;

import java.util.List;

public record WebhookProduct(
    long productId,
    String sku,
    String partnerSKU,
    String productName,
    String assetType,
    boolean hasSerial,
    boolean hasExpiration,
    String color,
    String size,
    String description,
    boolean isActive,
    List<String> units,
    List<Category> categories) {

  public record Category(String categoryCode, String categoryName) {
  }

  WebhookProduct withColor(String newColor) {
    return new WebhookProduct(productId, sku, partnerSKU, productName, assetType, hasSerial, hasExpiration, newColor,
        size, description, isActive, units, categories);
  }

  WebhookProduct withActive(boolean active) {
    return new WebhookProduct(productId, sku, partnerSKU, productName, assetType, hasSerial, hasExpiration, color,
        size, description, active, units, categories);
  }
}
