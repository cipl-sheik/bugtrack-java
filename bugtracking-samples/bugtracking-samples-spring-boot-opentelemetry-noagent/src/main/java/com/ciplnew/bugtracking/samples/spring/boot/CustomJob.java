package com.ciplnew.bugtracking.samples.spring.boot;

import com.ciplnew.bugtracking.spring.checkin.BugTrackCheckIn;
import com.ciplnew.bugtracking.spring.tracing.BugTrackTransaction;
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

  @Scheduled(fixedRate = 3 * 60 * 1000L)
  @BugTrackCheckIn("monitor_slug_2")
  void execute() throws InterruptedException {
    LOGGER.info("Executing scheduled job");
    Thread.sleep(2000L);
  }
}
