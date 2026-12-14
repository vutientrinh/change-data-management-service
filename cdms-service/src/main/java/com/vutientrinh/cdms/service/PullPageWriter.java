package com.vutientrinh.cdms.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.vutientrinh.cdms.client.FetchedPage;
import com.vutientrinh.cdms.dto.ChangeSource;
import com.vutientrinh.cdms.dto.IncomingProduct;
import com.vutientrinh.cdms.dto.IngestResult;
import com.vutientrinh.cdms.repository.PullCheckpointRepository;

@Component
public class PullPageWriter {

  private final IngestService ingestService;
  private final PullCheckpointRepository checkpoints;

  public PullPageWriter(IngestService ingestService, PullCheckpointRepository checkpoints) {
    this.ingestService = ingestService;
    this.checkpoints = checkpoints;
  }

  @Transactional
  public IngestResult store(FetchedPage page, int pageIndex, boolean lastPage, Instant now) {
    List<IncomingProduct> items = page.items().stream()
        .map(product -> new IncomingProduct(product, page.observedAt()))
        .toList();
    IngestResult result = ingestService.ingest(items, ChangeSource.PULL);
    if (lastPage) {
      checkpoints.complete(now);
    } else {
      checkpoints.advance(pageIndex + 1);
    }
    return result;
  }
}
