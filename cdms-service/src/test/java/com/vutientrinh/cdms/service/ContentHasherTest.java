package com.vutientrinh.cdms.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.vutientrinh.cdms.dto.CategoryDto;
import com.vutientrinh.cdms.dto.ProductDto;

class ContentHasherTest {
  private final ContentHasher hasher = new ContentHasher();

  @Test
  void ignoresListOrderWhitespaceAndBlankValues() {
    ProductDto a = product(" Red ", "", List.of("PCS", "BOX"),
        List.of(new CategoryDto("TOYS", "Toys"), new CategoryDto("BOOK", "Books")));
    ProductDto b = product("Red", null, List.of("BOX", "PCS"),
        List.of(new CategoryDto("BOOK", "Books"), new CategoryDto("TOYS", "Toys")));

    assertThat(hasher.fingerprint(a).hash()).isEqualTo(hasher.fingerprint(b).hash());
  }

  @Test
  void everyBusinessFieldChangesTheHash() {
    ProductDto base = product("Red", "M", List.of("PCS"), List.of(new CategoryDto("TOYS", "Toys")));
    String baseHash = hasher.fingerprint(base).hash();

    assertThat(hasher.fingerprint(product("Blue", "M", List.of("PCS"),
        List.of(new CategoryDto("TOYS", "Toys")))).hash()).isNotEqualTo(baseHash);
    assertThat(hasher.fingerprint(product("Red", "L", List.of("PCS"),
        List.of(new CategoryDto("TOYS", "Toys")))).hash()).isNotEqualTo(baseHash);
    assertThat(hasher.fingerprint(product("Red", "M", List.of("PCS", "BOX"),
        List.of(new CategoryDto("TOYS", "Toys")))).hash()).isNotEqualTo(baseHash);
    assertThat(hasher.fingerprint(product("Red", "M", List.of("PCS"),
        List.of(new CategoryDto("BOOK", "Books")))).hash()).isNotEqualTo(baseHash);
    ProductDto inactive = new ProductDto(1L, "SKU-1", "P-1", "Mug", "Single", false, false, "Red", "M", "d", false,
        List.of("PCS"), List.of(new CategoryDto("TOYS", "Toys")));
    assertThat(hasher.fingerprint(inactive).hash()).isNotEqualTo(baseHash);
  }

  @Test
  void separatorInsideAValueCannotForgeAnotherProduct() {
    ProductDto a = product("Red|M", null, List.of("PCS"), List.of());
    ProductDto b = product("Red", "M", List.of("PCS"), List.of());

    assertThat(hasher.fingerprint(a).hash()).isNotEqualTo(hasher.fingerprint(b).hash());
  }

  private static ProductDto product(String color, String size, List<String> units, List<CategoryDto> categories) {
    return new ProductDto(1L, "SKU-1", "P-1", "Mug", "Single", false, false, color, size, "d", true, units,
        categories);
  }
}
