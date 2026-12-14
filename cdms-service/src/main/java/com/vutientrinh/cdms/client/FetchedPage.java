package com.vutientrinh.cdms.client;

import java.time.Instant;
import java.util.List;

import com.vutientrinh.cdms.dto.ProductDto;

public record FetchedPage(List<ProductDto> items, Instant observedAt) {

  public FetchedPage {
    items = items == null ? List.of() : List.copyOf(items);
  }
}
