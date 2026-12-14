package com.vutientrinh.cdms.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.vutientrinh.cdms.dto.ChangeSource;
import com.vutientrinh.cdms.dto.ChangeType;

@Repository
public class ProductChangeRepository {
  public record CurrentState(int version, String contentHash, Instant observedAt) {
  }

  private final JdbcClient jdbc;

  public ProductChangeRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public void lockProduct(long productId) {
    jdbc.sql("SELECT pg_advisory_xact_lock(?)").param(productId).query(rs -> {
    });
  }

  public Optional<CurrentState> findCurrent(long productId) {
    return jdbc.sql("SELECT version, content_hash, observed_at FROM product_current WHERE product_id = ?")
        .param(productId)
        .query((rs, rowNum) -> new CurrentState(rs.getInt("version"), rs.getString("content_hash"),
            rs.getObject("observed_at", OffsetDateTime.class).toInstant()))
        .optional();
  }

  public void insertChange(long productId, int version, ChangeType type, ChangeSource source, String hash,
      Instant observedAt, String payloadJson) {
    jdbc.sql("""
        INSERT INTO product_changes
            (product_id, version, change_type, source, content_hash, observed_at, payload)
        VALUES (?, ?, ?, ?, ?, ?, CAST(? AS JSONB))
        """)
        .params(productId, version, type.name(), source.name(), hash, utc(observedAt), payloadJson)
        .update();
  }

  public void insertCurrent(long productId, int version, String hash, Instant observedAt, String payloadJson,
      ChangeSource source) {
    jdbc.sql("""
        INSERT INTO product_current
            (product_id, version, content_hash, observed_at, payload, last_source, updated_at)
        VALUES (?, ?, ?, ?, CAST(? AS JSONB), ?, now())
        """)
        .params(productId, version, hash, utc(observedAt), payloadJson, source.name())
        .update();
  }

  public void updateCurrent(long productId, int version, String hash, Instant observedAt, String payloadJson,
      ChangeSource source) {
    jdbc.sql("""
        UPDATE product_current
           SET version = ?, content_hash = ?, observed_at = ?, payload = CAST(? AS JSONB),
               last_source = ?, updated_at = now()
         WHERE product_id = ?
        """)
        .params(version, hash, utc(observedAt), payloadJson, source.name(), productId)
        .update();
  }

  public void advanceObservedAt(long productId, Instant observedAt) {
    jdbc.sql("UPDATE product_current SET observed_at = ? WHERE product_id = ? AND observed_at < ?")
        .params(utc(observedAt), productId, utc(observedAt))
        .update();
  }

  private static OffsetDateTime utc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
