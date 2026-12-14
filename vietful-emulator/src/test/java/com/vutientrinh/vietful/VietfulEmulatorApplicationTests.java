package com.vutientrinh.vietful;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "simulator.enabled=false",
    "simulator.seeder.count=25" })
@Testcontainers(disabledWithoutDocker = true)
class VietfulEmulatorApplicationTests {
  @Container
  @ServiceConnection
  static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16")
      .withUrlParam("currentSchema", "vietful");

  @LocalServerPort
  int port;

  @Autowired
  JsonMapper json;

  private final HttpClient http = HttpClient.newHttpClient();

  @Test
  void listsSeededProductsOrderedByIdWithVietfulFieldNames() throws Exception {
    HttpResponse<String> response = get("/api/v1/Products?PageIndex=0&PageSize=10");

    assertThat(response.statusCode()).isEqualTo(200);
    JsonNode items = json.readTree(response.body());
    assertThat(items.size()).isEqualTo(10);
    assertThat(items.get(0).get("productId").asLong()).isLessThan(items.get(1).get("productId").asLong());
    JsonNode first = items.get(0);
    assertThat(first.has("partnerSKU")).isTrue();
    assertThat(first.has("isActive")).isTrue();
    assertThat(first.get("units").get(0).isString()).isTrue();
    assertThat(first.get("categories").get(0).has("categoryCode")).isTrue();
  }

  @Test
  void rejectsInvalidPaging() throws Exception {
    HttpResponse<String> response = get("/api/v1/Products?PageSize=100000");

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(json.readTree(response.body()).get("code").asString()).isEqualTo("INVALID_PAGE_SIZE");
  }

  @Test
  void createUpdateAndDeactivateAProduct() throws Exception {
    String body = """
        [{"sku":"TEST-001","productName":"Test mug","unitCode":"PCS","unitName":"Piece",
          "color":"White","categories":[{"categoryCode":"HOME","categoryName":"Home & Living"}]},
         {"sku":"TEST-001","productName":"Same SKU again","unitCode":"PCS"}]
        """;
    JsonNode created = json.readTree(send("POST", "/api/v1/Products", body).body());
    assertThat(created.get(0).get("status").asBoolean()).isTrue();
    assertThat(created.get(1).get("status").asBoolean()).isFalse();
    assertThat(created.get(1).get("errors").get(0).get("code").asString()).isEqualTo("SKU_EXISTED");
    long id = created.get(0).get("productId").asLong();

    String update = """
        {"sku":"TEST-001","productName":"Test mug","unitCode":"PCS","color":"Black",
         "categories":[{"categoryCode":"HOME","categoryName":"Home & Living"}]}
        """;
    assertThat(send("PUT", "/api/v1/Products/" + id, update).statusCode()).isEqualTo(204);
    assertThat(send("PUT", "/api/v1/Products/" + id + "/de-activate", "").statusCode()).isEqualTo(204);

    JsonNode found = json.readTree(get("/api/v1/Products?SKUs=TEST-001").body()).get(0);
    assertThat(found.get("color").asString()).isEqualTo("Black");
    assertThat(found.get("isActive").asBoolean()).isFalse();
    assertThat(json.readTree(get("/api/v1/Products/TEST-001").body()).get("productId").asLong()).isEqualTo(id);
  }

  private HttpResponse<String> get(String path) throws Exception {
    return http.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> send(String method, String path, String body) throws Exception {
    HttpRequest request = HttpRequest.newBuilder(uri(path))
        .header("Content-Type", "application/json")
        .method(method, HttpRequest.BodyPublishers.ofString(body))
        .build();
    return http.send(request, HttpResponse.BodyHandlers.ofString());
  }

  private URI uri(String path) {
    return URI.create("http://localhost:" + port + path);
  }
}
