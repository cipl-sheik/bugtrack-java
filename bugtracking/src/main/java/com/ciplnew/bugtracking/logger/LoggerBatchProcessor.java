package com.ciplnew.bugtracking.logger;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.DataCategory;
import com.ciplnew.bugtracking.IBugTrackClient;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.BugTrackExecutorService;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLogEvent;
import com.ciplnew.bugtracking.BugTrackLogEvents;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.clientreport.DiscardReason;
import com.ciplnew.bugtracking.transport.ReusableCountLatch;
import com.ciplnew.bugtracking.util.JsonSerializationUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

@Open
public class LoggerBatchProcessor implements ILoggerBatchProcessor {

  public static final int FLUSH_AFTER_MS = 5000;
  public static final int MAX_BATCH_SIZE = 100;
  public static final int MAX_QUEUE_SIZE = 1000;

  protected final @NotNull BugTrackOptions options;
  private final @NotNull IBugTrackClient client;
  private final @NotNull Queue<BugTrackLogEvent> queue;
  private final @NotNull IBugTrackExecutorService executorService;
  private final @NotNull AtomicBoolean hasScheduled = new AtomicBoolean(false);
  protected volatile boolean hasAcceptedItem = false;
  private volatile boolean isShuttingDown = false;

  private final @NotNull ReusableCountLatch pendingCount = new ReusableCountLatch();

  public LoggerBatchProcessor(
      final @NotNull BugTrackOptions options, final @NotNull IBugTrackClient client) {
    this(options, client, new BugTrackExecutorService(options));
  }

  @ApiStatus.Internal
  @TestOnly
  public LoggerBatchProcessor(
      final @NotNull BugTrackOptions options,
      final @NotNull IBugTrackClient client,
      final @NotNull IBugTrackExecutorService executorService) {
    this.options = options;
    this.client = client;
    this.queue = new ConcurrentLinkedQueue<>();
    this.executorService = executorService;
  }

  @Override
  public void add(final @NotNull BugTrackLogEvent logEvent) {
    if (isShuttingDown) {
      return;
    }
    if (pendingCount.getCount() >= MAX_QUEUE_SIZE) {
      options
          .getClientReportRecorder()
          .recordLostEvent(DiscardReason.QUEUE_OVERFLOW, DataCategory.LogItem);
      final long lostBytes =
          JsonSerializationUtils.byteSizeOf(options.getSerializer(), options.getLogger(), logEvent);
      options
          .getClientReportRecorder()
          .recordLostEvent(DiscardReason.QUEUE_OVERFLOW, DataCategory.LogByte, lostBytes);
      return;
    }
    pendingCount.increment();
    queue.offer(logEvent);
    hasAcceptedItem = true;
    maybeSchedule(false);
  }

  @SuppressWarnings("FutureReturnValueIgnored")
  @Override
  public void close(final boolean isRestarting) {
    isShuttingDown = true;
    if (isRestarting && hasAcceptedItem) {
      maybeSchedule(true);
      executorService.submit(() -> executorService.close(options.getShutdownTimeoutMillis()));
      return;
    }
    // On restart, reaching this path means the executor never had anything scheduled, so
    // synchronous shutdown should be immediate.
    executorService.close(options.getShutdownTimeoutMillis());
    while (!queue.isEmpty()) {
      flushBatch();
    }
  }

  @SuppressWarnings("FutureReturnValueIgnored")
  private void maybeSchedule(boolean immediately) {
    if (immediately) {
      // any already scheduled task may be far in the future, we want to schedule something that
      // runs right away
      hasScheduled.set(true);
    } else if (!hasScheduled.compareAndSet(false, true)) {
      // was already true, no need to schedule again
      return;
    }
    final int flushAfterMs = immediately ? 0 : FLUSH_AFTER_MS;
    try {
      executorService.schedule(new BatchRunnable(), flushAfterMs);
    } catch (RejectedExecutionException e) {
      hasScheduled.set(false);
      options.getLogger().log(BugTrackLevel.WARNING, "Logs batch processor flush task rejected", e);
    }
  }

  @Override
  public void flush(long timeoutMillis) {
    if (!hasAcceptedItem) {
      return;
    }
    maybeSchedule(true);
    try {
      pendingCount.waitTillZero(timeoutMillis, TimeUnit.MILLISECONDS);
    } catch (InterruptedException e) {
      options.getLogger().log(BugTrackLevel.ERROR, "Failed to flush log events", e);
      Thread.currentThread().interrupt();
    }
  }

  private void flush() {
    flushInternal();
    hasScheduled.set(false);
    if (!queue.isEmpty()) {
      maybeSchedule(false);
    }
  }

  private void flushInternal() {
    do {
      flushBatch();
    } while (queue.size() >= MAX_BATCH_SIZE);
  }

  private void flushBatch() {
    final @NotNull List<BugTrackLogEvent> logEvents = new ArrayList<>(MAX_BATCH_SIZE);
    do {
      final @Nullable BugTrackLogEvent logEvent = queue.poll();
      if (logEvent != null) {
        logEvents.add(logEvent);
      }
    } while (!queue.isEmpty() && logEvents.size() < MAX_BATCH_SIZE);

    if (!logEvents.isEmpty()) {
      client.captureBatchedLogEvents(new BugTrackLogEvents(logEvents));
      for (int i = 0; i < logEvents.size(); i++) {
        pendingCount.decrement();
      }
    }
  }

  private class BatchRunnable implements Runnable {

    @Override
    public void run() {
      flush();
    }
  }
}
