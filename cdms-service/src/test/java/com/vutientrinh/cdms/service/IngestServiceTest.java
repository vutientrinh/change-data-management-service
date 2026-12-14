package com.vutientrinh.cdms.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.vutientrinh.cdms.TestcontainersConfiguration;
import com.vutientrinh.cdms.dto.CategoryDto;
import com.vutientrinh.cdms.dto.ChangeSource;
import com.vutientrinh.cdms.dto.IncomingProduct;
import com.vutientrinh.cdms.dto.IngestResult;
import com.vutientrinh.cdms.dto.ProductDto;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class IngestServiceTest {
  private static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

  @Autowired
  IngestService ingestService;

  @Autowired
  JdbcClient jdbc;

  @BeforeEach
  void cleanTables() {
    jdbc.sql("TRUNCATE product_changes, product_current").update();
  }

  @Test
  void newProductIsStoredAsVersionOne() {
    IngestResult result = ingest(product(1, "Red"), T0, ChangeSource.PULL);

    assertThat(result).isEqualTo(new IngestResult(1, 0, 0, 0, 0));
    assertThat(versions(1)).containsExactly(1);
    assertThat(changeTypes(1)).containsExactly("CREATED");
  }

  @Test
  void sameContentAgainIsNotStored() {
    ingest(product(1, "Red"), T0, ChangeSource.PULL);

    IngestResult again = ingest(product(1, "Red"), T0.plusSeconds(60), ChangeSource.WEBHOOK);

    assertThat(again.duplicates()).isEqualTo(1);
    assertThat(changeCount()).isEqualTo(1);
  }

  @Test
  void changedContentIsStoredAsNextVersion() {
    ingest(product(1, "Red"), T0, ChangeSource.PULL);

    IngestResult result = ingest(product(1, "Blue"), T0.plusSeconds(60), ChangeSource.PULL);

    assertThat(result.updated()).isEqualTo(1);
    assertThat(versions(1)).containsExactly(1, 2);
    assertThat(changeTypes(1)).containsExactly("CREATED", "UPDATED");
  }

  @Test
  void olderDataArrivingLateIsStale() {
    ingest(product(1, "Blue"), T0.plusSeconds(60), ChangeSource.WEBHOOK);

    IngestResult late = ingest(product(1, "Red"), T0, ChangeSource.PULL);

    assertThat(late.stale()).isEqualTo(1);
    assertThat(currentColor(1)).isEqualTo("Blue");
    assertThat(changeCount()).isEqualTo(1);
  }

  @Test
  void duplicateMovesObservedAtSoThatOlderEventsBecomeStale() {
    ingest(product(1, "Red"), T0, ChangeSource.PULL);
    ingest(product(1, "Red"), T0.plusSeconds(120), ChangeSource.PULL);

    IngestResult delayed = ingest(product(1, "Blue"), T0.plusSeconds(60), ChangeSource.WEBHOOK);

    assertThat(delayed.stale()).isEqualTo(1);
    assertThat(currentColor(1)).isEqualTo("Red");
  }

  @Test
  void revertToAnEarlierValueIsARealChange() {
    ingest(product(1, "Red"), T0, ChangeSource.PULL);
    ingest(product(1, "Blue"), T0.plusSeconds(1), ChangeSource.PULL);
    ingest(product(1, "Red"), T0.plusSeconds(2), ChangeSource.PULL);

    assertThat(versions(1)).containsExactly(1, 2, 3);
  }

  @Test
  void listOrderDoesNotCountAsAChange() {
    ProductDto a = new ProductDto(1L, "SKU-1", "P-1", "Mug", "Single", false, false, "Red", "M", "d", true,
        List.of("PCS", "BOX"), List.of(new CategoryDto("TOYS", "Toys"), new CategoryDto("BOOK", "Books")));
    ProductDto b = new ProductDto(1L, "SKU-1", "P-1", "Mug", "Single", false, false, "Red", "M", "d", true,
        List.of("BOX", "PCS"), List.of(new CategoryDto("BOOK", "Books"), new CategoryDto("TOYS", "Toys")));
    ingest(a, T0, ChangeSource.PULL);

    assertThat(ingest(b, T0.plusSeconds(1), ChangeSource.EXCEL).duplicates()).isEqualTo(1);
  }

  @Test
  void severalStatesOfOneProductInOneBatchAreAppliedOldestFirst() {
    List<IncomingProduct> batch = List.of(
        new IncomingProduct(product(1, "Green"), T0.plusSeconds(2)),
        new IncomingProduct(product(1, "Red"), T0),
        new IncomingProduct(product(1, "Blue"), T0.plusSeconds(1)),
        new IncomingProduct(product(1, "Blue"), T0.plusSeconds(1)));

    IngestResult result = ingestService.ingest(batch, ChangeSource.WEBHOOK);

    assertThat(result).isEqualTo(new IngestResult(1, 2, 1, 0, 0));
    assertThat(currentColor(1)).isEqualTo("Green");
  }

  @Test
  void invalidItemsAreRejectedWithoutBlockingTheOthers() {
    ProductDto noSku = new ProductDto(2L, " ", null, "x", null, null, null, null, null, null, true, null, null);
    List<IncomingProduct> batch = List.of(
        new IncomingProduct(product(1, "Red"), T0),
        new IncomingProduct(noSku, T0),
        new IncomingProduct(product(3, "Red"), null));

    IngestResult result = ingestService.ingest(batch, ChangeSource.EXCEL);

    assertThat(result).isEqualTo(new IngestResult(1, 0, 0, 0, 2));
  }

  @Test
  void concurrentIdenticalWritesStoreExactlyOneChange() throws Exception {
    List<Callable<IngestResult>> writers = IntStream.range(0, 10)
        .<Callable<IngestResult>>mapToObj(i -> () -> ingest(product(1, "Red"), T0, ChangeSource.WEBHOOK))
        .toList();

    List<IngestResult> results = runConcurrently(writers);

    assertThat(results.stream().mapToInt(IngestResult::created).sum()).isEqualTo(1);
    assertThat(results.stream().mapToInt(IngestResult::duplicates).sum()).isEqualTo(9);
    assertThat(changeCount()).isEqualTo(1);
  }

  @Test
  void concurrentDifferentWritesAreAllKeptWithoutGapsOrDuplicates() throws Exception {
    List<Callable<IngestResult>> writers = IntStream.range(0, 10)
        .<Callable<IngestResult>>mapToObj(i -> () -> ingest(product(1, "Color-" + i), T0, ChangeSource.WEBHOOK))
        .toList();

    runConcurrently(writers);

    assertThat(versions(1)).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
  }

  @Test
  void concurrentOverlappingBatchesDoNotDeadlock() throws Exception {
    List<Callable<IngestResult>> writers = IntStream.range(0, 8)
        .<Callable<IngestResult>>mapToObj(w -> () -> {
          List<IncomingProduct> batch = new ArrayList<>();
          for (int id = 1; id <= 20; id++) {
            batch.add(new IncomingProduct(product(id, "W" + w), T0));
          }
          if (w % 2 == 1) {
            java.util.Collections.reverse(batch);
          }
          return ingestService.ingest(batch, ChangeSource.WEBHOOK);
        })
        .toList();

    List<IngestResult> results = runConcurrently(writers);

    assertThat(results.stream().mapToInt(IngestResult::stored).sum()).isEqualTo(8 * 20);
    assertThat(jdbc.sql("SELECT count(*) FROM product_current").query(Long.class).single()).isEqualTo(20L);
  }

  private IngestResult ingest(ProductDto product, Instant observedAt, ChangeSource source) {
    return ingestService.ingest(List.of(new IncomingProduct(product, observedAt)), source);
  }

  private static ProductDto product(long id, String color) {
    return new ProductDto(id, "SKU-" + id, "P-" + id, "Mug " + id, "Single", false, false, color, "M",
        "A mug", true, List.of("PCS"), List.of(new CategoryDto("HOME", "Home & Living")));
  }

  private static <T> List<T> runConcurrently(List<Callable<T>> tasks) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
    try {
      CountDownLatch start = new CountDownLatch(1);
      List<Future<T>> futures = new ArrayList<>();
      for (Callable<T> task : tasks) {
        futures.add(pool.submit(() -> {
          start.await();
          return task.call();
        }));
      }
      start.countDown();
      List<T> results = new ArrayList<>();
      for (Future<T> f : futures) {
        results.add(f.get());
      }
      return results;
    } finally {
      pool.shutdownNow();
    }
  }

  private List<Integer> versions(long productId) {
    return jdbc.sql("SELECT version FROM product_changes WHERE product_id = ? ORDER BY version")
        .param(productId).query(Integer.class).list();
  }

  private List<String> changeTypes(long productId) {
    return jdbc.sql("SELECT change_type FROM product_changes WHERE product_id = ? ORDER BY version")
        .param(productId).query(String.class).list();
  }

  private long changeCount() {
    return jdbc.sql("SELECT count(*) FROM product_changes").query(Long.class).single();
  }

  private String currentColor(long productId) {
    return jdbc.sql("SELECT payload->>'color' FROM product_current WHERE product_id = ?")
        .param(productId).query(String.class).single();
  }
}
