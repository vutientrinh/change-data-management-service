package com.vutientrinh.cdms.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.vutientrinh.cdms.dto.CategoryDto;
import com.vutientrinh.cdms.dto.ProductDto;

import tools.jackson.databind.json.JsonMapper;

@Component
public class ContentHasher {
  record CanonicalProduct(
      long productId,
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
      List<CategoryDto> categories) {
  }

  public record Fingerprint(String canonicalJson, String hash) {
  }

  private static final Comparator<CategoryDto> CATEGORY_ORDER = Comparator
      .comparing(CategoryDto::categoryCode, Comparator.nullsFirst(Comparator.naturalOrder()))
      .thenComparing(CategoryDto::categoryName, Comparator.nullsFirst(Comparator.naturalOrder()));

  private final JsonMapper mapper = JsonMapper.builder().build();

  public Fingerprint fingerprint(ProductDto product) {
    String json = mapper.writeValueAsString(canonicalize(product));
    return new Fingerprint(json, sha256(json));
  }

  CanonicalProduct canonicalize(ProductDto p) {
    List<String> units = p.units() == null ? List.of()
        : p.units().stream().map(ContentHasher::clean).filter(Objects::nonNull).sorted().toList();
    List<CategoryDto> categories = p.categories() == null ? List.of()
        : p.categories().stream()
            .filter(Objects::nonNull)
            .map(c -> new CategoryDto(clean(c.categoryCode()), clean(c.categoryName())))
            .sorted(CATEGORY_ORDER)
            .toList();
    return new CanonicalProduct(p.productId(), clean(p.sku()), clean(p.partnerSKU()), clean(p.productName()),
        clean(p.assetType()), Boolean.TRUE.equals(p.hasSerial()), Boolean.TRUE.equals(p.hasExpiration()),
        clean(p.color()), clean(p.size()), clean(p.description()),
        !Boolean.FALSE.equals(p.isActive()), units, categories);
  }

  private static String clean(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }

  private static String sha256(String text) {
    try {
      byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 not available", e);
    }
  }
}
