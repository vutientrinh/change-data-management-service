package com.vutientrinh.callback;

public record WebhookEvent(String eventId, byte[] body) {
}
