package com.vutientrinh.vietful.product.dto;

import java.util.List;

public record ProductDetailResponse(
    Long productId,
    String productName,
    String sku,
    String partnerSKU,
    String assetType,
    boolean hasSerial,
    boolean isExpiryDate,
    String color,
    String size,
    String description,
    boolean isActive,
    List<UnitItem> units,
    List<CategoryItem> categories) {
}
