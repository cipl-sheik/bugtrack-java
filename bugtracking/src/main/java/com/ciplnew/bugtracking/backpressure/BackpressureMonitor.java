package com.ciplnew.bugtracking.backpressure;

import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BackpressureMonitor implements IBackpressureMonitor, Runnable {
  static final int MAX_DOWNSAMPLE_FACTOR = 10;
  private static final int INITIAL_CHECK_DELAY_IN_MS = 500;
  private static final int CHECK_INTERVAL_IN_MS = 10 * 1000;

  private final @NotNull BugTrackOptions bugtrackOptions;
  private final @NotNull IScopes scopes;
  private final @Nullable IBugTrackExecutorService executorService;
  private int downsampleFactor = 0;
  private volatile @Nullable Future<?> latestScheduledRun = null;
  private final @NotNull AutoClosableReentrantLock lock = new AutoClosableReentrantLock();

  /**
   * @deprecated reads the executor from the deprecated {@link BugTrackOptions#getExecutorService()};
   *     it will be removed in 9.0.
   */
  @Deprecated
  public BackpressureMonitor(
      final @NotNull BugTrackOptions bugtrackOptions, final @NotNull IScopes scopes) {
    this.bugtrackOptions = bugtrackOptions;
    this.scopes = scopes;
    this.executorService = null;
  }

  @ApiStatus.Internal
  public BackpressureMonitor(
      final @NotNull BugTrackOptions bugtrackOptions,
      final @NotNull IScopes scopes,
      final @NotNull IBugTrackExecutorService executorService) {
    this.bugtrackOptions = bugtrackOptions;
    this.scopes = scopes;
    this.executorService = executorService;
  }

  @Override
  public void start() {
    reschedule(INITIAL_CHECK_DELAY_IN_MS);
  }

  @Override
  public void run() {
    checkHealth();
    reschedule(CHECK_INTERVAL_IN_MS);
  }

  @Override
  public int getDownsampleFactor() {
    return downsampleFactor;
  }

  @Override
  public void close() {
    final @Nullable Future<?> currentRun = latestScheduledRun;
    if (currentRun != null) {
      try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
        currentRun.cancel(true);
      }
    }
  }

  void checkHealth() {
    if (isHealthy()) {
      if (downsampleFactor > 0) {
        bugtrackOptions
            .getLogger()
            .log(BugTrackLevel.DEBUG, "Health check positive, reverting to normal sampling.");
      }
      downsampleFactor = 0;
    } else {
      if (downsampleFactor < MAX_DOWNSAMPLE_FACTOR) {
        downsampleFactor++;
        bugtrackOptions
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "Health check negative, downsampling with a factor of %d",
                downsampleFactor);
      }
    }
  }

  @SuppressWarnings("FutureReturnValueIgnored")
  private void reschedule(final int delay) {
    final @NotNull IBugTrackExecutorService executorService =
        this.executorService != null
            ? this.executorService
            : LegacyOptionsBridge.executorOf(bugtrackOptions);
    if (!executorService.isClosed()) {
      try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
        try {
          latestScheduledRun = executorService.schedule(this, delay);
        } catch (RejectedExecutionException e) {
          bugtrackOptions
              .getLogger()
              .log(BugTrackLevel.WARNING, "Backpressure monitor reschedule task rejected", e);
        }
      }
    }
  }

  private boolean isHealthy() {
    return scopes.isHealthy();
  }
}
