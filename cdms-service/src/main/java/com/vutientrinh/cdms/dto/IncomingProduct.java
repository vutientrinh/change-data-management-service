package com.vutientrinh.cdms.dto;

import java.time.Instant;

public record IncomingProduct(ProductDto product, Instant observedAt) {
}
