package com.vutientrinh.vietful.product;

import jakarta.persistence.Embeddable;

@Embeddable
public record ProductCategory(String categoryCode, String categoryName) {
}
