package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.protocol.Feedback;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import com.ciplnew.bugtracking.transport.RateLimiter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class NoOpBugTrackClient implements IBugTrackClient {

  private static final NoOpBugTrackClient instance = new NoOpBugTrackClient();

  private NoOpBugTrackClient() {}

  public static NoOpBugTrackClient getInstance() {
    return instance;
  }

  @Override
  public boolean isEnabled() {
    return false;
  }

  @Override
  public @NotNull BugTrackId captureEvent(
      @NotNull BugTrackEvent event, @Nullable IScope scope, @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public void close(final boolean isRestarting) {}

  @Override
  public void close() {}

  @Override
  public void flush(long timeoutMillis) {}

  @Override
  public @NotNull BugTrackId captureFeedback(
      @NotNull Feedback feedback, @Nullable Hint hint, @NotNull IScope scope) {
    return BugTrackId.EMPTY_ID;
  }

  @Deprecated
  @Override
  public void captureUserFeedback(@NotNull UserFeedback userFeedback) {}

  @Override
  public void captureSession(@NotNull Session session, @Nullable Hint hint) {}

  @Override
  public BugTrackId captureEnvelope(@NotNull BugTrackEnvelope envelope, @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureTransaction(
      @NotNull BugTrackTransaction transaction,
      @Nullable TraceContext traceContext,
      @Nullable IScope scope,
      @Nullable Hint hint,
      @Nullable ProfilingTraceData profilingTraceData) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureProfileChunk(
      final @NotNull ProfileChunk profileChunk, final @Nullable IScope scope) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureCheckIn(
      @NotNull CheckIn checkIn, @Nullable IScope scope, @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureReplayEvent(
      @NotNull BugTrackReplayEvent event, @Nullable IScope scope, @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public void captureLog(@NotNull BugTrackLogEvent logEvent, @Nullable IScope scope) {
    // do nothing
  }

  @Override
  public void captureMetric(
      @NotNull BugTrackMetricsEvent metricsEvent, @Nullable IScope scope, @Nullable Hint hint) {
    // do nothing
  }

  @ApiStatus.Internal
  @Override
  public void captureBatchedLogEvents(@NotNull BugTrackLogEvents logEvents) {
    // do nothing
  }

  @ApiStatus.Internal
  @Override
  public void captureBatchedMetricsEvents(@NotNull BugTrackMetricsEvents metricsEvents) {
    // do nothing
  }

  @Override
  public @Nullable RateLimiter getRateLimiter() {
    return null;
  }
}
