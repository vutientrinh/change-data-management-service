package com.vutientrinh.vietful.product;

import java.util.Collection;

import org.springframework.data.jpa.domain.Specification;

final class ProductSpecifications {
  private ProductSpecifications() {
  }

  static Specification<Product> keyword(String keyword) {
    return (root, query, cb) -> {
      String pattern = "%" + escapeLike(keyword.toLowerCase()) + "%";
      return cb.or(
          cb.like(cb.lower(root.get("sku")), pattern, '\\'),
          cb.like(cb.lower(root.get("productName")), pattern, '\\'));
    };
  }

  static Specification<Product> skuIn(Collection<String> skus) {
    return (root, query, cb) -> root.get("sku").in(skus);
  }

  static Specification<Product> partnerSkuIn(Collection<String> partnerSkus) {
    return (root, query, cb) -> root.get("partnerSku").in(partnerSkus);
  }

  private static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
