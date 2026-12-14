package com.vutientrinh.cdms.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PullCheckpointRepository {

  public record Checkpoint(int nextPageIndex, Instant runStartedAt, Instant lastCompletedAt) {
  }

  private final JdbcClient jdbc;

  public PullCheckpointRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Checkpoint load() {
    return jdbc.sql("SELECT next_page_index, run_started_at, last_completed_at FROM pull_checkpoint WHERE id = 1")
        .query((rs, rowNum) -> new Checkpoint(rs.getInt("next_page_index"), instant(rs, "run_started_at"),
            instant(rs, "last_completed_at")))
        .single();
  }

  public void startRun(Instant startedAt) {
    jdbc.sql("UPDATE pull_checkpoint SET next_page_index = 0, run_started_at = ?, updated_at = now() WHERE id = 1")
        .param(utc(startedAt))
        .update();
  }

  public void advance(int nextPageIndex) {
    jdbc.sql("UPDATE pull_checkpoint SET next_page_index = ?, updated_at = now() WHERE id = 1")
        .param(nextPageIndex)
        .update();
  }

  public void complete(Instant completedAt) {
    jdbc.sql("""
        UPDATE pull_checkpoint
           SET next_page_index = 0, run_started_at = NULL, last_completed_at = ?, updated_at = now()
         WHERE id = 1
        """)
        .param(utc(completedAt))
        .update();
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
    return value == null ? null : value.toInstant();
  }

  private static OffsetDateTime utc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
