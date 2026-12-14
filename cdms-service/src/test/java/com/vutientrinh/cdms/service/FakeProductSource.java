package com.vutientrinh.cdms.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

import com.vutientrinh.cdms.client.FetchedPage;
import com.vutientrinh.cdms.client.ProductSource;
import com.vutientrinh.cdms.dto.CategoryDto;
import com.vutientrinh.cdms.dto.ProductDto;
import com.vutientrinh.cdms.exception.VietfulUnavailableException;

class FakeProductSource implements ProductSource {

  private final List<ProductDto> products = new ArrayList<>();
  private final AtomicInteger calls = new AtomicInteger();
  private volatile Integer failAtPage;
  private volatile CountDownLatch entered;
  private volatile CountDownLatch release;

  @Override
  public synchronized FetchedPage fetchPage(int pageIndex, int pageSize) {
    calls.incrementAndGet();
    if (entered != null) {
      entered.countDown();
      await(release);
    }
    if (failAtPage != null && failAtPage == pageIndex) {
      throw new VietfulUnavailableException("Injected failure at page " + pageIndex, null);
    }
    int from = Math.min(pageIndex * pageSize, products.size());
    int to = Math.min(from + pageSize, products.size());
    return new FetchedPage(List.copyOf(products.subList(from, to)),
        Instant.now().truncatedTo(ChronoUnit.MICROS));
  }

  synchronized void reset() {
    products.clear();
    calls.set(0);
    failAtPage = null;
    entered = null;
    release = null;
  }

  synchronized void addProducts(int count) {
    int start = products.size() + 1;
    for (int id = start; id < start + count; id++) {
      products.add(new ProductDto((long) id, "SKU-" + id, "P-" + id, "Product " + id, "Single", false, false,
          "Red", "M", "Description " + id, true, List.of("PCS"), List.of(new CategoryDto("HOME", "Home"))));
    }
  }

  synchronized void change(long productId, UnaryOperator<ProductDto> change) {
    products.replaceAll(p -> p.productId() == productId ? change.apply(p) : p);
  }

  void failAtPage(Integer pageIndex) {
    this.failAtPage = pageIndex;
  }

  void blockNextFetch(CountDownLatch entered, CountDownLatch release) {
    this.entered = entered;
    this.release = release;
  }

  int calls() {
    return calls.get();
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(10, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
