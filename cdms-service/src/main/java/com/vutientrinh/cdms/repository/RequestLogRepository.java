package com.vutientrinh.cdms.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class RequestLogRepository {

  private final JdbcClient jdbc;

  public RequestLogRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public boolean register(String requestKey, String requestType) {
    int inserted = jdbc.sql("""
        INSERT INTO processed_requests (request_key, request_type)
        VALUES (?, ?)
        ON CONFLICT (request_key) DO NOTHING
        """)
        .params(requestKey, requestType)
        .update();
    return inserted == 1;
  }
}
