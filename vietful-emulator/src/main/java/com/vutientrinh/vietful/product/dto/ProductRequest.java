package com.vutientrinh.vietful.product.dto;

import java.util.List;

public record ProductRequest(
    String sku,
    String partnerSKU,
    String productName,
    String unitCode,
    String unitName,
    Integer serialType,
    Boolean isExpiryDate,
    String assetType,
    String color,
    String size,
    String description,
    List<CategoryItem> categories,
    List<ProductUnitItem> productUnits) {
}
