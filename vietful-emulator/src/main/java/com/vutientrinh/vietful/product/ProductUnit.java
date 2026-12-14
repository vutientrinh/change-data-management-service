package com.vutientrinh.vietful.product;

import jakarta.persistence.Embeddable;

@Embeddable
public record ProductUnit(
    String unitCode,
    String unitName,
    int baseUnitQty,
    boolean isBaseUnit,
    Double weight,
    Double length,
    Double width,
    Double height,
    Double costPrice,
    Double sellingPrice) {
  public ProductUnit withSellingPrice(Double newPrice) {
    return new ProductUnit(unitCode, unitName, baseUnitQty, isBaseUnit, weight, length, width, height,
        costPrice, newPrice);
  }
}
