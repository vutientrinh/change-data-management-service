package com.vutientrinh.cdms.dto;

public record IngestResult(int created, int updated, int duplicates, int stale, int rejected) {
  public static IngestResult empty() {
    return new IngestResult(0, 0, 0, 0, 0);
  }

  public IngestResult plus(IngestResult other) {
    return new IngestResult(created + other.created, updated + other.updated, duplicates + other.duplicates,
        stale + other.stale, rejected + other.rejected);
  }

  public int stored() {
    return created + updated;
  }
}
