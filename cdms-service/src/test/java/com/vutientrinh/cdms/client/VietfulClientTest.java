package com.vutientrinh.cdms.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntFunction;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.vutientrinh.cdms.config.PullProperties;
import com.vutientrinh.cdms.config.VietfulProperties;
import com.vutientrinh.cdms.exception.VietfulUnavailableException;

class VietfulClientTest {

  private static final String ONE_PRODUCT = """
      [{"productId":7,"sku":"SKU-7","partnerSKU":"P-7","productName":"Mug","assetType":"Single",
        "hasSerial":false,"hasExpiration":false,"color":"Red","size":"M","description":"A mug",
        "isActive":true,"units":["PCS"],"categories":[{"categoryCode":"HOME","categoryName":"Home"}]}]
      """;

  private record Reply(int status, String body, long delayMs) {
  }

  private HttpServer server;
  private final AtomicInteger calls = new AtomicInteger();
  private final AtomicReference<String> lastQuery = new AtomicReference<>();

  @AfterEach
  void stop() {
    if (server != null) {
      server.stop(0);
    }
  }

  @Test
  void readsAPageAndMapsVietfulFieldNames() throws IOException {
    VietfulClient client = clientFor(call -> new Reply(200, ONE_PRODUCT, 0), 2);

    FetchedPage page = client.fetchPage(2, 50);

    assertThat(lastQuery.get()).contains("PageIndex=2").contains("PageSize=50");
    assertThat(page.observedAt()).isNotNull();
    assertThat(page.items()).hasSize(1);
    assertThat(page.items().get(0).partnerSKU()).isEqualTo("P-7");
    assertThat(page.items().get(0).isActive()).isTrue();
    assertThat(page.items().get(0).categories().get(0).categoryCode()).isEqualTo("HOME");
  }

  @Test
  void retriesServerErrorsThenSucceeds() throws IOException {
    VietfulClient client = clientFor(call -> call <= 2 ? new Reply(503, "{}", 0) : new Reply(200, ONE_PRODUCT, 0), 3);

    FetchedPage page = client.fetchPage(0, 10);

    assertThat(page.items()).hasSize(1);
    assertThat(calls.get()).isEqualTo(3);
  }

  @Test
  void givesUpAfterMaxRetries() throws IOException {
    VietfulClient client = clientFor(call -> new Reply(503, "{}", 0), 2);

    assertThatThrownBy(() -> client.fetchPage(0, 10)).isInstanceOf(VietfulUnavailableException.class);
    assertThat(calls.get()).isEqualTo(3);
  }

  @Test
  void doesNotRetryClientErrors() throws IOException {
    VietfulClient client = clientFor(call -> new Reply(400, "{\"code\":\"INVALID_PAGE_SIZE\"}", 0), 3);

    assertThatThrownBy(() -> client.fetchPage(0, 100000)).isInstanceOf(VietfulUnavailableException.class);
    assertThat(calls.get()).isEqualTo(1);
  }

  @Test
  void slowAnswersTimeOutAndAreRetried() throws IOException {
    VietfulClient client = clientFor(call -> new Reply(200, ONE_PRODUCT, 1500), 1);

    assertThatThrownBy(() -> client.fetchPage(0, 10)).isInstanceOf(VietfulUnavailableException.class);
    assertThat(calls.get()).isEqualTo(2);
  }

  private VietfulClient clientFor(IntFunction<Reply> replies, int maxRetries) throws IOException {
    server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.setExecutor(Executors.newCachedThreadPool());
    server.createContext("/api/v1/Products", exchange -> answer(exchange, replies.apply(calls.incrementAndGet())));
    server.start();

    VietfulProperties vietful = new VietfulProperties("http://localhost:" + server.getAddress().getPort(),
        Duration.ofSeconds(1), Duration.ofMillis(300));
    PullProperties pull = new PullProperties(true, Duration.ofSeconds(30), 500, maxRetries, Duration.ofMillis(10),
        10000);
    return new VietfulClient(RestClient.builder(), vietful, pull, Clock.systemUTC());
  }

  private void answer(HttpExchange exchange, Reply reply) throws IOException {
    lastQuery.set(exchange.getRequestURI().getQuery());
    try {
      Thread.sleep(reply.delayMs());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    try {
      exchange.sendResponseHeaders(reply.status(), body.length);
      exchange.getResponseBody().write(body);
    } catch (IOException ignored) {
    } finally {
      exchange.close();
    }
  }
}
