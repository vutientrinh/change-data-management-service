package com.vutientrinh.cdms.dto;

import java.util.List;

public record ProductDto(
    Long productId,
    String sku,
    String partnerSKU,
    String productName,
    String assetType,
    Boolean hasSerial,
    Boolean hasExpiration,
    String color,
    String size,
    String description,
    Boolean isActive,
    List<String> units,
    List<CategoryDto> categories) {
}
