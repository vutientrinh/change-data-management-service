package com.vutientrinh.cdms.dto;

public record PullRunResult(int startPage, int pages, IngestResult total, long durationMs) {
}
