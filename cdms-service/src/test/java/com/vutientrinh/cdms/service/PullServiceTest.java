package com.vutientrinh.cdms.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.vutientrinh.cdms.TestcontainersConfiguration;
import com.vutientrinh.cdms.dto.ProductDto;
import com.vutientrinh.cdms.dto.PullRunResult;
import com.vutientrinh.cdms.exception.PullAlreadyRunningException;
import com.vutientrinh.cdms.exception.VietfulUnavailableException;
import com.vutientrinh.cdms.repository.PullCheckpointRepository.Checkpoint;

@SpringBootTest
@Import({ TestcontainersConfiguration.class, PullServiceTest.FakeSourceConfiguration.class })
class PullServiceTest {

  @TestConfiguration(proxyBeanMethods = false)
  static class FakeSourceConfiguration {

    @Bean
    @Primary
    FakeProductSource fakeProductSource() {
      return new FakeProductSource();
    }
  }

  @Autowired
  PullService pullService;

  @Autowired
  FakeProductSource source;

  @Autowired
  JdbcClient jdbc;

  @BeforeEach
  void reset() {
    jdbc.sql("TRUNCATE product_changes, product_current").update();
    jdbc.sql("UPDATE pull_checkpoint SET next_page_index = 0, run_started_at = NULL, last_completed_at = NULL")
        .update();
    source.reset();
  }

  @Test
  void firstRunStoresEveryProductAndCompletes() {
    source.addProducts(1200);

    PullRunResult result = pullService.runOnce();

    assertThat(result.pages()).isEqualTo(3);
    assertThat(source.calls()).isEqualTo(3);
    assertThat(result.total().created()).isEqualTo(1200);
    Checkpoint checkpoint = pullService.status();
    assertThat(checkpoint.nextPageIndex()).isZero();
    assertThat(checkpoint.runStartedAt()).isNull();
    assertThat(checkpoint.lastCompletedAt()).isNotNull();
  }

  @Test
  void secondRunWithoutChangesStoresNothing() {
    source.addProducts(1200);
    pullService.runOnce();

    PullRunResult second = pullService.runOnce();

    assertThat(second.total().stored()).isZero();
    assertThat(second.total().duplicates()).isEqualTo(1200);
    assertThat(changeCount()).isEqualTo(1200);
  }

  @Test
  void changedProductsAreStoredAsUpdates() {
    source.addProducts(1200);
    pullService.runOnce();
    for (long id = 1; id <= 5; id++) {
      source.change(id, p -> recolor(p, "Blue"));
    }

    PullRunResult result = pullService.runOnce();

    assertThat(result.total().updated()).isEqualTo(5);
    assertThat(result.total().created()).isZero();
  }

  @Test
  void failedRunResumesFromCheckpointWithoutDuplicates() {
    source.addProducts(1200);
    source.failAtPage(1);

    assertThatThrownBy(() -> pullService.runOnce()).isInstanceOf(VietfulUnavailableException.class);
    assertThat(pullService.status().nextPageIndex()).isEqualTo(1);
    assertThat(pullService.status().runStartedAt()).isNotNull();
    assertThat(changeCount()).isEqualTo(500);

    source.failAtPage(null);
    PullRunResult resumed = pullService.runOnce();

    assertThat(resumed.startPage()).isEqualTo(1);
    assertThat(resumed.total().created()).isEqualTo(700);
    assertThat(changeCount()).isEqualTo(1200);
    assertThat(pullService.status().nextPageIndex()).isZero();
  }

  @Test
  void emptyCatalogueCompletesImmediately() {
    PullRunResult result = pullService.runOnce();

    assertThat(result.pages()).isEqualTo(1);
    assertThat(result.total().stored()).isZero();
    assertThat(pullService.status().lastCompletedAt()).isNotNull();
  }

  @Test
  void secondRunIsRejectedWhileOneIsInProgress() throws Exception {
    source.addProducts(10);
    CountDownLatch entered = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    source.blockNextFetch(entered, release);

    CompletableFuture<PullRunResult> first = CompletableFuture.supplyAsync(pullService::runOnce);
    assertThat(entered.await(10, TimeUnit.SECONDS)).isTrue();

    assertThatThrownBy(() -> pullService.runOnce()).isInstanceOf(PullAlreadyRunningException.class);

    release.countDown();
    assertThat(first.get(10, TimeUnit.SECONDS).total().created()).isEqualTo(10);
  }

  private long changeCount() {
    return jdbc.sql("SELECT count(*) FROM product_changes").query(Long.class).single();
  }

  private static ProductDto recolor(ProductDto p, String color) {
    return new ProductDto(p.productId(), p.sku(), p.partnerSKU(), p.productName(), p.assetType(), p.hasSerial(),
        p.hasExpiration(), color, p.size(), p.description(), p.isActive(), p.units(), p.categories());
  }
}
