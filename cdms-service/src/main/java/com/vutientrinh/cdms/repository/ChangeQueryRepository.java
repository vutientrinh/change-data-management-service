package com.vutientrinh.cdms.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ChangeQueryRepository {

  public record ChangeRow(long id, long productId, int version, String changeType, String source,
      Instant observedAt, Instant receivedAt, String payloadJson) {
  }

  public record CountRow(String source, String changeType, long count) {
  }

  private final JdbcClient jdbc;

  public ChangeQueryRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public List<ChangeRow> findLatest(Long productId, String source, int limit) {
    StringBuilder sql = new StringBuilder("""
        SELECT id, product_id, version, change_type, source, observed_at, received_at, payload::text AS payload
          FROM product_changes
         WHERE 1 = 1
        """);
    List<Object> params = new ArrayList<>();
    if (productId != null) {
      sql.append(" AND product_id = ?");
      params.add(productId);
    }
    if (source != null) {
      sql.append(" AND source = ?");
      params.add(source);
    }
    sql.append(" ORDER BY id DESC LIMIT ?");
    params.add(limit);
    return jdbc.sql(sql.toString())
        .params(params)
        .query((rs, rowNum) -> new ChangeRow(rs.getLong("id"), rs.getLong("product_id"), rs.getInt("version"),
            rs.getString("change_type"), rs.getString("source"),
            rs.getObject("observed_at", OffsetDateTime.class).toInstant(),
            rs.getObject("received_at", OffsetDateTime.class).toInstant(), rs.getString("payload")))
        .list();
  }

  public List<CountRow> countBySourceAndType() {
    return jdbc.sql("""
        SELECT source, change_type, count(*) AS cnt
          FROM product_changes
         GROUP BY source, change_type
         ORDER BY source, change_type
        """)
        .query((rs, rowNum) -> new CountRow(rs.getString("source"), rs.getString("change_type"), rs.getLong("cnt")))
        .list();
  }

  public long countProducts() {
    return jdbc.sql("SELECT count(*) FROM product_current").query(Long.class).single();
  }
}
