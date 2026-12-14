package com.vutientrinh.cdms.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("cdms.vietful")
public record VietfulProperties(
    @DefaultValue("http://localhost:8081") String baseUrl,
    @DefaultValue("2s") Duration connectionTimeout,
    @DefaultValue("5s") Duration readTimeout) {
}
