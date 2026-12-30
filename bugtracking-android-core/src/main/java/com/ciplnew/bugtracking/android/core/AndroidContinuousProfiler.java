package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.DataCategory.All;
import static com.ciplnew.bugtracking.IConnectionStatusProvider.ConnectionStatus.DISCONNECTED;
import static java.util.concurrent.TimeUnit.SECONDS;

import android.os.Build;
import com.ciplnew.bugtracking.CompositePerformanceCollector;
import com.ciplnew.bugtracking.DataCategory;
import com.ciplnew.bugtracking.IContinuousProfiler;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.NoOpScopes;
import com.ciplnew.bugtracking.PerformanceCollectionData;
import com.ciplnew.bugtracking.ProfileChunk;
import com.ciplnew.bugtracking.ProfileLifecycle;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackNanotimeDate;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.TracesSampler;
import com.ciplnew.bugtracking.android.core.internal.util.BugTrackFrameMetricsCollector;
import com.ciplnew.bugtracking.profiling.ProfileRecordingState;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.time.EpochClock;
import com.ciplnew.bugtracking.time.MonotonicTicker;
import com.ciplnew.bugtracking.transport.RateLimiter;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import com.ciplnew.bugtracking.util.LazyEvaluator;
import com.ciplnew.bugtracking.util.BugTrackRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

/**
 * Legacy Android implementation of {@link IContinuousProfiler}, using Android's {@code
 * Debug.startMethodTracingSampling} See {@link PerfettoContinuousProfiler} for the new
 * implementation using {@code ProfilingManager}, available on API 35+.
 */
@ApiStatus.Internal
public final class AndroidContinuousProfiler
    implements IContinuousProfiler, RateLimiter.IRateLimitObserver {
  private static final long MAX_CHUNK_DURATION_MILLIS = 60000;

  private final @NotNull ILogger logger;
  private final @Nullable String profilingTracesDirPath;
  private final int profilingTracesHz;
  private final @NotNull LazyEvaluator.Evaluator<IBugTrackExecutorService> executorServiceSupplier;
  private final @NotNull EpochClock epochClock;
  private final @NotNull MonotonicTicker ticker;
  private final @NotNull BuildInfoProvider buildInfoProvider;
  private boolean isInitialized = false;
  private final @NotNull BugTrackFrameMetricsCollector frameMetricsCollector;
  private @Nullable AndroidProfiler profiler = null;
  private boolean isRunning = false;
  private @Nullable IScopes scopes;
  private @Nullable Future<?> stopFuture;
  private @Nullable CompositePerformanceCollector performanceCollector;
  private final @NotNull List<ProfileChunk.Builder> payloadBuilders = new ArrayList<>();
  private @NotNull BugTrackId profilerId = BugTrackId.EMPTY_ID;
  private @NotNull BugTrackId chunkId = BugTrackId.EMPTY_ID;
  private final @NotNull AtomicBoolean isClosed = new AtomicBoolean(false);
  private @NotNull BugTrackDate startProfileChunkTimestamp = new BugTrackNanotimeDate();
  private volatile boolean shouldSample = true;
  private boolean shouldStop = false;
  private boolean isSampled = false;
  private int rootSpanCounter = 0;

  private final AutoClosableReentrantLock lock = new AutoClosableReentrantLock();
  private final AutoClosableReentrantLock payloadLock = new AutoClosableReentrantLock();

  public AndroidContinuousProfiler(
      final @NotNull BuildInfoProvider buildInfoProvider,
      final @NotNull BugTrackFrameMetricsCollector frameMetricsCollector,
      final @NotNull ILogger logger,
      final @Nullable String profilingTracesDirPath,
      final int profilingTracesHz,
      final @NotNull LazyEvaluator.Evaluator<IBugTrackExecutorService> executorServiceSupplier,
      final @NotNull EpochClock epochClock,
      final @NotNull MonotonicTicker ticker) {
    this.logger = logger;
    this.frameMetricsCollector = frameMetricsCollector;
    this.buildInfoProvider = buildInfoProvider;
    this.profilingTracesDirPath = profilingTracesDirPath;
    this.profilingTracesHz = profilingTracesHz;
    this.executorServiceSupplier = executorServiceSupplier;
    this.epochClock = epochClock;
    this.ticker = ticker;
  }

  private void init() {
    // We initialize it only once
    if (isInitialized) {
      return;
    }
    isInitialized = true;
    if (profilingTracesDirPath == null) {
      logger.log(
          BugTrackLevel.WARNING,
          "Disabling profiling because no profiling traces dir path is defined in options.");
      return;
    }
    if (profilingTracesHz <= 0) {
      logger.log(
          BugTrackLevel.WARNING,
          "Disabling profiling because trace rate is set to %d",
          profilingTracesHz);
      return;
    }

    profiler =
        new AndroidProfiler(
            profilingTracesDirPath,
            (int) SECONDS.toMicros(1) / profilingTracesHz,
            frameMetricsCollector,
            null,
            logger,
            epochClock,
            ticker);
  }

  @Override
  public void startProfiler(
      final @NotNull ProfileLifecycle profileLifecycle,
      final @NotNull TracesSampler tracesSampler) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      if (shouldSample) {
        isSampled = tracesSampler.sampleSessionProfile(BugTrackRandom.current().nextDouble());
        shouldSample = false;
      }
      if (!isSampled) {
        logger.log(BugTrackLevel.DEBUG, "Profiler was not started due to sampling decision.");
        return;
      }
      // A stop only takes effect when the current chunk ends, so a start before then cancels it.
      shouldStop = false;
      switch (profileLifecycle) {
        case TRACE:
          // rootSpanCounter should never be negative, unless the user changed profile lifecycle
          // while
          // the profiler is running or close() is called. This is just a safety check.
          if (rootSpanCounter < 0) {
            rootSpanCounter = 0;
          }
          rootSpanCounter++;
          break;
        case MANUAL:
          // We check if the profiler is already running and log a message only in manual mode,
          // since
          // in trace mode we can have multiple concurrent traces
          if (isRunning()) {
            logger.log(BugTrackLevel.DEBUG, "Profiler is already running.");
            return;
          }
          break;
      }
      if (!isRunning()) {
        logger.log(BugTrackLevel.DEBUG, "Started Profiler.");
        start();
      }
    }
  }

  private void initScopes() {
    if ((scopes == null || scopes == NoOpScopes.getInstance())
        && BugTrack.getCurrentScopes() != NoOpScopes.getInstance()) {
      this.scopes = BugTrack.getCurrentScopes();
      this.performanceCollector =
          BugTrack.getCurrentScopes().getOptions().getCompositePerformanceCollector();
      final @Nullable RateLimiter rateLimiter = scopes.getRateLimiter();
      if (rateLimiter != null) {
        rateLimiter.addRateLimitObserver(this);
      }
    }
  }

  private void start() {
    initScopes();

    // Debug.startMethodTracingSampling() is only available since Lollipop, but Android Profiler
    // causes crashes on api 21 -> https://github.com/getbugtrack/bugtrack-java/issues/3392
    if (buildInfoProvider.getSdkInfoVersion() < Build.VERSION_CODES.LOLLIPOP_MR1) return;

    // Let's initialize trace folder and profiling interval
    init();
    // init() didn't create profiler, should never happen
    if (profiler == null) {
      return;
    }

    if (scopes != null) {
      final @Nullable RateLimiter rateLimiter = scopes.getRateLimiter();
      if (rateLimiter != null
          && (rateLimiter.isActiveForCategory(All)
              || rateLimiter.isActiveForCategory(DataCategory.ProfileChunkUi))) {
        logger.log(BugTrackLevel.WARNING, "SDK is rate limited. Stopping profiler.");
        // Let's stop and reset profiler id, as the profile is now broken anyway
        stop(false);
        return;
      }

      // If device is offline, we don't start the profiler, to avoid flooding the cache
      // TODO .getConnectionStatus() may be blocking, investigate if this can be done async
      if (scopes.getOptions().getConnectionStatusProvider().getConnectionStatus() == DISCONNECTED) {
        logger.log(BugTrackLevel.WARNING, "Device is offline. Stopping profiler.");
        // Let's stop and reset profiler id, as the profile is now broken anyway
        stop(false);
        return;
      }
      startProfileChunkTimestamp = scopes.getOptions().getDateProvider().now();
    } else {
      startProfileChunkTimestamp = new BugTrackNanotimeDate();
    }
    final AndroidProfiler.ProfileStartData startData = profiler.start();
    // check if profiling started
    if (startData == null) {
      return;
    }

    isRunning = true;

    if (profilerId.equals(BugTrackId.EMPTY_ID)) {
      profilerId = new BugTrackId();
    }

    if (chunkId.equals(BugTrackId.EMPTY_ID)) {
      chunkId = new BugTrackId();
    }

    if (performanceCollector != null) {
      performanceCollector.start(chunkId.toString());
    }

    try {
      stopFuture =
          executorServiceSupplier.evaluate().schedule(() -> stop(true), MAX_CHUNK_DURATION_MILLIS);
    } catch (RejectedExecutionException e) {
      logger.log(
          BugTrackLevel.ERROR,
          "Failed to schedule profiling chunk finish. Did you call BugTrack.close()?",
          e);
      shouldStop = true;
    }
  }

  @Override
  public void stopProfiler(final @NotNull ProfileLifecycle profileLifecycle) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      switch (profileLifecycle) {
        case TRACE:
          rootSpanCounter--;
          // If there are active spans, and profile lifecycle is trace, we don't stop the profiler
          if (rootSpanCounter > 0) {
            return;
          }
          // rootSpanCounter should never be negative, unless the user changed profile lifecycle
          // while the profiler is running or close() is called. This is just a safety check.
          if (rootSpanCounter < 0) {
            rootSpanCounter = 0;
          }
          shouldStop = true;
          break;
        case MANUAL:
          shouldStop = true;
          break;
      }
    }
  }

  private void stop(final boolean restartProfiler) {
    initScopes();
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      if (stopFuture != null) {
        stopFuture.cancel(true);
      }
      // check if profiler was created and it's running
      if (profiler == null || !isRunning) {
        // When the profiler is stopped due to an error (e.g. offline or rate limited), reset the
        // ids
        profilerId = BugTrackId.EMPTY_ID;
        chunkId = BugTrackId.EMPTY_ID;
        return;
      }

      // onTransactionStart() is only available since Lollipop_MR1
      // and SystemClock.elapsedRealtimeNanos() since Jelly Bean
      if (buildInfoProvider.getSdkInfoVersion() < Build.VERSION_CODES.LOLLIPOP_MR1) {
        return;
      }

      List<PerformanceCollectionData> performanceCollectionData = null;
      if (performanceCollector != null) {
        performanceCollectionData = performanceCollector.stop(chunkId.toString());
      }

      final AndroidProfiler.ProfileEndData endData =
          profiler.endAndCollect(false, performanceCollectionData);

      // check if profiler end successfully
      if (endData == null) {
        logger.log(
            BugTrackLevel.ERROR,
            "An error occurred while collecting a profile chunk, and it won't be sent.");
      } else {
        // The scopes can be null if the profiler is started before the SDK is initialized (app
        // start profiling), meaning there's no scopes to send the chunks. In that case, we store
        // the data in a list and send it when the next chunk is finished.
        try (final @NotNull IBugTrackLifecycleToken ignored2 = payloadLock.acquire()) {
          payloadBuilders.add(
              new ProfileChunk.Builder(
                  profilerId,
                  chunkId,
                  endData.measurementsMap,
                  endData.traceFile,
                  startProfileChunkTimestamp,
                  ProfileChunk.PLATFORM_ANDROID));
        }
      }

      isRunning = false;
      // A chunk is finished. Next chunk will have a different id.
      chunkId = BugTrackId.EMPTY_ID;

      if (scopes != null) {
        sendChunks(scopes, scopes.getOptions());
      }

      if (restartProfiler && !shouldStop) {
        logger.log(BugTrackLevel.DEBUG, "Profile chunk finished. Starting a new one.");
        start();
      } else {
        // When the profiler is stopped manually, we have to reset its id
        profilerId = BugTrackId.EMPTY_ID;
        logger.log(BugTrackLevel.DEBUG, "Profile chunk finished.");
      }
    }
  }

  @Override
  public void reevaluateSampling() {
    shouldSample = true;
  }

  @Override
  public void close(final boolean isTerminating) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      rootSpanCounter = 0;
      shouldStop = true;
      if (isTerminating) {
        stop(false);
        isClosed.set(true);
      }
    }
  }

  @Override
  public @NotNull BugTrackId getProfilerId() {
    return profilerId;
  }

  @Override
  public @NotNull BugTrackId getChunkId() {
    return chunkId;
  }

  /**
   * This profiler does not track the outcome of its profiling requests, so the answer is always
   * unknown.
   */
  @Override
  public @NotNull ProfileRecordingState getProfileRecordingState(
      final @NotNull BugTrackId profilerId,
      final @NotNull BugTrackDate startTime,
      final @NotNull BugTrackDate endTime) {
    return ProfileRecordingState.UNKNOWN;
  }

  @SuppressWarnings("FutureReturnValueIgnored")
  private void sendChunks(final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    try {
      executorServiceSupplier
          .evaluate()
          .submit(() -> {
            // SDK is closed, we don't send the chunks
            if (isClosed.get()) {
              return;
            }
            final ArrayList<ProfileChunk> payloads = new ArrayList<>(payloadBuilders.size());
            try (final @NotNull IBugTrackLifecycleToken ignored = payloadLock.acquire()) {
              for (ProfileChunk.Builder builder : payloadBuilders) {
                payloads.add(builder.build(options));
              }
              payloadBuilders.clear();
            }
            for (ProfileChunk payload : payloads) {
              scopes.captureProfileChunk(payload);
            }
          });
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.DEBUG, "Failed to send profile chunks.", e);
    }
  }

  @Override
  public boolean isRunning() {
    return isRunning;
  }

  @VisibleForTesting
  @Nullable
  Future<?> getStopFuture() {
    return stopFuture;
  }

  @VisibleForTesting
  public int getRootSpanCounter() {
    return rootSpanCounter;
  }

  @Override
  public void onRateLimitChanged(@NotNull RateLimiter rateLimiter) {
    // We stop the profiler as soon as we are rate limited, to avoid the performance overhead
    if (rateLimiter.isActiveForCategory(All)
        || rateLimiter.isActiveForCategory(DataCategory.ProfileChunkUi)) {
      logger.log(BugTrackLevel.WARNING, "SDK is rate limited. Stopping profiler.");
      stop(false);
    }
    // If we are not rate limited anymore, we don't do anything: the profile is broken, so it's
    // useless to restart it automatically
  }
}
