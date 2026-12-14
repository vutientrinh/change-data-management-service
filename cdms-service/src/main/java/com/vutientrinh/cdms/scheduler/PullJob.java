package com.vutientrinh.cdms.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;

import com.vutientrinh.cdms.exception.PullAlreadyRunningException;
import com.vutientrinh.cdms.exception.VietfulUnavailableException;
import com.vutientrinh.cdms.service.PullService;

@Component
@ConditionalOnProperty(name = "cdms.pull.enabled", havingValue = "true", matchIfMissing = true)
public class PullJob {

  private static final Logger log = LoggerFactory.getLogger(PullJob.class);

  private final PullService pullService;

  public PullJob(PullService pullService) {
    this.pullService = pullService;
  }

  @Scheduled(initialDelayString = "${cdms.pull.initial-delay:5000}", fixedDelayString = "${cdms.pull.interval:30000}")
  public void run() {
    try {
      pullService.runOnce();
    } catch (PullAlreadyRunningException e) {
      log.info("Scheduled pull skipped: another run is in progress");
    } catch (VietfulUnavailableException e) {
      log.warn("Pull aborted, will resume from checkpoint: {}", e.getMessage());
    } catch (DataAccessException | TransactionException e) {
      log.error("Pull aborted by a database error, will resume from checkpoint", e);
    } catch (RuntimeException e) {
      log.error("Pull aborted", e);
    }
  }
}
