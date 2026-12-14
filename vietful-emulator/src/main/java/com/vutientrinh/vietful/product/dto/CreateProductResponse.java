package com.vutientrinh.vietful.product.dto;

import java.util.List;

public record CreateProductResponse(
    Long productId,
    String sku,
    String partnerSKU,
    List<String> barcodes,
    List<ErrorResponse> errors,
    boolean status) {
  public static CreateProductResponse success(Long productId, String sku, String partnerSku) {
    return new CreateProductResponse(productId, sku, partnerSku, null, null, true);
  }

  public static CreateProductResponse failure(String sku, String partnerSku, List<ErrorResponse> errors) {
    return new CreateProductResponse(null, sku, partnerSku, null, errors, false);
  }
}
