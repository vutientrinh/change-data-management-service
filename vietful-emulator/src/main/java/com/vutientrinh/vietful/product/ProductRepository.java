package com.vutientrinh.vietful.product;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
  Optional<Product> findByPartnerSku(String partnerSku);

  boolean existsBySku(String sku);

  boolean existsByPartnerSku(String partnerSku);

  boolean existsBySkuAndProductIdNot(String sku, Long productId);

  boolean existsByPartnerSkuAndProductIdNot(String partnerSku, Long productId);

  @Query(value = "SELECT product_id FROM products ORDER BY random() LIMIT :limit", nativeQuery = true)
  List<Long> findRandomIds(@Param("limit") int limit);
}
