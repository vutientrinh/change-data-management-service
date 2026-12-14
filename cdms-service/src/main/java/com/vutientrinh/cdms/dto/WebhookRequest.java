package com.vutientrinh.cdms.dto;

import java.time.Instant;
import java.util.List;

public record WebhookRequest(Instant occurredAt, List<ProductDto> products) {
}
