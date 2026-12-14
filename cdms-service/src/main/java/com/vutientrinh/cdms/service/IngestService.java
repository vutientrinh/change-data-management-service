package com.vutientrinh.cdms.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vutientrinh.cdms.dto.ChangeSource;
import com.vutientrinh.cdms.dto.ChangeType;
import com.vutientrinh.cdms.dto.IncomingProduct;
import com.vutientrinh.cdms.dto.IngestResult;
import com.vutientrinh.cdms.repository.ProductChangeRepository;
import com.vutientrinh.cdms.repository.ProductChangeRepository.CurrentState;
import com.vutientrinh.cdms.service.ContentHasher.Fingerprint;

@Service
public class IngestService {
  private static final Logger log = LoggerFactory.getLogger(IngestService.class);

  private static final Comparator<IncomingProduct> PROCESSING_ORDER = Comparator
      .comparing((IncomingProduct in) -> in.product().productId())
      .thenComparing(IncomingProduct::observedAt);

  enum Decision {
    CREATED, UPDATED, DUPLICATE, STALE
  }

  private final ProductChangeRepository repository;
  private final ContentHasher hasher;

  public IngestService(ProductChangeRepository repository, ContentHasher hasher) {
    this.repository = repository;
    this.hasher = hasher;
  }

  @Transactional
  public IngestResult ingest(List<IncomingProduct> batch, ChangeSource source) {
    List<IncomingProduct> valid = new ArrayList<>(batch.size());
    int rejected = 0;
    for (IncomingProduct in : batch) {
      if (isValid(in)) {
        valid.add(in);
      } else {
        rejected++;
        log.warn("Rejected invalid product from {}: {}", source, in);
      }
    }
    valid.sort(PROCESSING_ORDER);

    int created = 0;
    int updated = 0;
    int duplicates = 0;
    int stale = 0;
    for (IncomingProduct in : valid) {
      switch (apply(in, source)) {
        case CREATED -> created++;
        case UPDATED -> updated++;
        case DUPLICATE -> duplicates++;
        case STALE -> stale++;
      }
    }
    IngestResult result = new IngestResult(created, updated, duplicates, stale, rejected);
    log.debug("Ingest from {}: {}", source, result);
    return result;
  }

  private Decision apply(IncomingProduct in, ChangeSource source) {
    long productId = in.product().productId();
    Fingerprint fp = hasher.fingerprint(in.product());

    repository.lockProduct(productId);
    Optional<CurrentState> current = repository.findCurrent(productId);

    if (current.isEmpty()) {
      repository.insertChange(productId, 1, ChangeType.CREATED, source, fp.hash(), in.observedAt(),
          fp.canonicalJson());
      repository.insertCurrent(productId, 1, fp.hash(), in.observedAt(), fp.canonicalJson(), source);
      return Decision.CREATED;
    }

    CurrentState state = current.get();
    if (in.observedAt().isBefore(state.observedAt())) {
      return Decision.STALE;
    }
    if (state.contentHash().equals(fp.hash())) {
      repository.advanceObservedAt(productId, in.observedAt());
      return Decision.DUPLICATE;
    }

    int next = state.version() + 1;
    repository.insertChange(productId, next, ChangeType.UPDATED, source, fp.hash(), in.observedAt(),
        fp.canonicalJson());
    repository.updateCurrent(productId, next, fp.hash(), in.observedAt(), fp.canonicalJson(), source);
    return Decision.UPDATED;
  }

  private static boolean isValid(IncomingProduct in) {
    return in != null
        && in.observedAt() != null
        && in.product() != null
        && in.product().productId() != null
        && in.product().productId() > 0
        && in.product().sku() != null
        && !in.product().sku().isBlank();
  }
}
