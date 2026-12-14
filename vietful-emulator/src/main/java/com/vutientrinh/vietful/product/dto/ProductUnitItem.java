package com.vutientrinh.vietful.product.dto;

public record ProductUnitItem(
    String unitCode,
    String unitName,
    Double weight,
    Double length,
    Double width,
    Double height,
    Integer baseUnitQty,
    Double costPrice,
    Double sellingPrice,
    Boolean isBaseUnit) {
}
