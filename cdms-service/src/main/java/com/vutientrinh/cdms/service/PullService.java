package com.vutientrinh.cdms.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.vutientrinh.cdms.client.FetchedPage;
import com.vutientrinh.cdms.client.ProductSource;
import com.vutientrinh.cdms.config.PullProperties;
import com.vutientrinh.cdms.dto.IngestResult;
import com.vutientrinh.cdms.dto.PullRunResult;
import com.vutientrinh.cdms.exception.PullAlreadyRunningException;
import com.vutientrinh.cdms.repository.PullCheckpointRepository;
import com.vutientrinh.cdms.repository.PullCheckpointRepository.Checkpoint;

@Service
public class PullService {

  private static final Logger log = LoggerFactory.getLogger(PullService.class);

  private final ProductSource source;
  private final PullPageWriter writer;
  private final PullCheckpointRepository checkpoints;
  private final PullProperties properties;
  private final Clock clock;
  private final AtomicBoolean running = new AtomicBoolean(false);

  public PullService(ProductSource source, PullPageWriter writer, PullCheckpointRepository checkpoints,
      PullProperties properties, Clock clock) {
    this.source = source;
    this.writer = writer;
    this.checkpoints = checkpoints;
    this.properties = properties;
    this.clock = clock;
  }

  public PullRunResult runOnce() {
    if (!running.compareAndSet(false, true)) {
      throw new PullAlreadyRunningException();
    }
    try {
      return run();
    } finally {
      running.set(false);
    }
  }

  public Checkpoint status() {
    return checkpoints.load();
  }

  private PullRunResult run() {
    Instant startedAt = now();
    Checkpoint checkpoint = checkpoints.load();
    int startPage = checkpoint.nextPageIndex();
    if (startPage == 0 || checkpoint.runStartedAt() == null) {
      startPage = 0;
      checkpoints.startRun(startedAt);
    } else {
      log.info("Resuming interrupted pull from page {} (run started at {})", startPage,
          checkpoint.runStartedAt());
    }

    int pageSize = properties.pageSize();
    int page = startPage;
    int pages = 0;
    IngestResult total = IngestResult.empty();
    while (true) {
      if (pages >= properties.maxPagesPerRun()) {
        throw new IllegalStateException("Pull stopped after " + pages + " pages without reaching the last page");
      }
      FetchedPage fetched = source.fetchPage(page, pageSize);
      boolean lastPage = fetched.items().size() < pageSize;
      total = total.plus(writer.store(fetched, page, lastPage, now()));
      pages++;
      if (lastPage) {
        break;
      }
      page++;
    }

    PullRunResult result = new PullRunResult(startPage, pages, total,
        Duration.between(startedAt, now()).toMillis());
    log.info("Pull finished: {} page(s) from page {}, created={} updated={} duplicates={} stale={} rejected={} in {} ms",
        pages, startPage, total.created(), total.updated(), total.duplicates(), total.stale(), total.rejected(),
        result.durationMs());
    return result;
  }

  private Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }
}
