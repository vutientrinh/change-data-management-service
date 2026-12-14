package com.vutientrinh.cdms.dto;

public record WebhookResult(String eventId, boolean duplicate, IngestResult result) {
}
