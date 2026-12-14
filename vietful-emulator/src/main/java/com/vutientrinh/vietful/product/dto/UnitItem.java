package com.vutientrinh.vietful.product.dto;

public record UnitItem(
    String unitCode,
    String unitName,
    Double length,
    Double width,
    Double height,
    Double weight,
    Double costPrice,
    Double sellingPrice) {
}
