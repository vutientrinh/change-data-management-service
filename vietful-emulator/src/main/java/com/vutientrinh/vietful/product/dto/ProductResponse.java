package com.vutientrinh.vietful.product.dto;

import java.util.List;

public record ProductResponse(
    Long productId,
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
    List<CategoryItem> categories) {
}
