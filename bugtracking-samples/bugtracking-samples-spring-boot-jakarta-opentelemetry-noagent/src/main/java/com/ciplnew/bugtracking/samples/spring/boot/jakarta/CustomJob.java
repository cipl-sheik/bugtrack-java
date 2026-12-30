package com.ciplnew.bugtracking.samples.spring.boot.jakarta;

import com.ciplnew.bugtracking.spring.jakarta.checkin.BugTrackCheckIn;
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTransaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * {@link BugTrackTransaction} added on the class level, creates transaction around each method
 * execution of every method of the annotated class.
 */
@Component
@BugTrackTransaction(operation = "scheduled")
public class CustomJob {

  private static final Logger LOGGER = LoggerFactory.getLogger(CustomJob.class);

  @BugTrackCheckIn("monitor_slug_1")
  @Scheduled(fixedRate = 3 * 60 * 1000L)
  void execute() throws InterruptedException {
    LOGGER.info("Executing scheduled job");
    Thread.sleep(2000L);
  }
}
