package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.logger.ILoggerApi;
import com.ciplnew.bugtracking.logger.NoOpLoggerApi;
import com.ciplnew.bugtracking.metrics.IMetricsApi;
import com.ciplnew.bugtracking.metrics.NoOpMetricsApi;
import com.ciplnew.bugtracking.protocol.Feedback;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import com.ciplnew.bugtracking.protocol.User;
import com.ciplnew.bugtracking.transport.RateLimiter;
import com.ciplnew.bugtracking.util.LazyEvaluator;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class NoOpScopes implements IScopes {

  private static final NoOpScopes instance = new NoOpScopes();

  private final @NotNull LazyEvaluator<BugTrackOptions> emptyOptions =
      new LazyEvaluator<>(() -> BugTrackOptions.empty());

  private NoOpScopes() {}

  public static NoOpScopes getInstance() {
    return instance;
  }

  @Override
  public boolean isEnabled() {
    return false;
  }

  @Override
  public @NotNull BugTrackId captureEvent(@NotNull BugTrackEvent event, @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureEvent(
      @NotNull BugTrackEvent event, @Nullable Hint hint, @NotNull ScopeCallback callback) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureMessage(@NotNull String message, @NotNull BugTrackLevel level) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureMessage(
      @NotNull String message, @NotNull BugTrackLevel level, @NotNull ScopeCallback callback) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureFeedback(
      @NotNull Feedback feedback, @Nullable Hint hint, @Nullable ScopeCallback callback) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureEnvelope(@NotNull BugTrackEnvelope envelope, @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureException(@NotNull Throwable throwable, @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureException(
      @NotNull Throwable throwable, @Nullable Hint hint, @NotNull ScopeCallback callback) {
    return BugTrackId.EMPTY_ID;
  }

  @Deprecated
  @Override
  public void captureUserFeedback(@NotNull UserFeedback userFeedback) {}

  @Override
  public void startSession() {}

  @Override
  public void endSession() {}

  @Override
  public void close() {}

  @Override
  public void close(final boolean isRestarting) {}

  @Override
  public void addBreadcrumb(@NotNull Breadcrumb breadcrumb, @Nullable Hint hint) {}

  @Override
  public void addBreadcrumb(final @NotNull Breadcrumb breadcrumb) {}

  @Override
  public void setLevel(@Nullable BugTrackLevel level) {}

  @Override
  public void setTransaction(@Nullable String transaction) {}

  @Override
  public void setUser(@Nullable User user) {}

  @Override
  public void setFingerprint(@NotNull List<String> fingerprint) {}

  @Override
  public void clearBreadcrumbs() {}

  @Override
  public void setTag(@Nullable String key, @Nullable String value) {}

  @Override
  public void removeTag(@Nullable String key) {}

  @Override
  public void setExtra(@Nullable String key, @Nullable String value) {}

  @Override
  public void removeExtra(@Nullable String key) {}

  @Override
  public @NotNull BugTrackId getLastEventId() {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull IBugTrackLifecycleToken pushScope() {
    return NoOpScopesLifecycleToken.getInstance();
  }

  @Override
  public @NotNull IBugTrackLifecycleToken pushIsolationScope() {
    return NoOpScopesLifecycleToken.getInstance();
  }

  /**
   * @deprecated please call {@link IBugTrackLifecycleToken#close()} on the token returned by {@link
   *     IScopes#pushScope()} or {@link IScopes#pushIsolationScope()} instead.
   */
  @Override
  @Deprecated
  public void popScope() {}

  @Override
  public void withScope(@NotNull ScopeCallback callback) {
    callback.run(NoOpScope.getInstance());
  }

  @Override
  public void withIsolationScope(@NotNull ScopeCallback callback) {
    callback.run(NoOpScope.getInstance());
  }

  @Override
  public void configureScope(@Nullable ScopeType scopeType, @NotNull ScopeCallback callback) {}

  @Override
  public void bindClient(@NotNull IBugTrackClient client) {}

  @Override
  public boolean isHealthy() {
    return true;
  }

  @Override
  public void flush(long timeoutMillis) {}

  /**
   * @deprecated please use {@link IScopes#forkedScopes(String)} or {@link
   *     IScopes#forkedCurrentScope(String)} instead.
   */
  @Deprecated
  @Override
  public @NotNull IHub clone() {
    return NoOpHub.getInstance();
  }

  @Override
  public @NotNull IScopes forkedScopes(@NotNull String creator) {
    return NoOpScopes.getInstance();
  }

  @Override
  public @NotNull IScopes forkedCurrentScope(@NotNull String creator) {
    return NoOpScopes.getInstance();
  }

  @Override
  public @NotNull IScopes forkedRootScopes(final @NotNull String creator) {
    return NoOpScopes.getInstance();
  }

  @Override
  public @NotNull IBugTrackLifecycleToken makeCurrent() {
    return NoOpScopesLifecycleToken.getInstance();
  }

  @Override
  @ApiStatus.Internal
  public @NotNull IScope getScope() {
    return NoOpScope.getInstance();
  }

  @Override
  @ApiStatus.Internal
  public @NotNull IScope getIsolationScope() {
    return NoOpScope.getInstance();
  }

  @Override
  @ApiStatus.Internal
  public @NotNull IScope getGlobalScope() {
    return NoOpScope.getInstance();
  }

  @Override
  public @Nullable IScopes getParentScopes() {
    return null;
  }

  @Override
  public boolean isAncestorOf(@Nullable IScopes otherScopes) {
    return false;
  }

  @Override
  public @NotNull BugTrackId captureTransaction(
      final @NotNull BugTrackTransaction transaction,
      final @Nullable TraceContext traceContext,
      final @Nullable Hint hint,
      final @Nullable ProfilingTraceData profilingTraceData) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull BugTrackId captureProfileChunk(@NotNull ProfileChunk profileChunk) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull ITransaction startTransaction(
      @NotNull TransactionContext transactionContext,
      @NotNull TransactionOptions transactionOptions) {
    return NoOpTransaction.getInstance();
  }

  @Override
  public void startProfiler() {}

  @Override
  public void stopProfiler() {}

  @Override
  public void setSpanContext(
      final @NotNull Throwable throwable,
      final @NotNull ISpan spanContext,
      final @NotNull String transactionName) {}

  @Override
  public @Nullable ISpan getSpan() {
    return null;
  }

  @Override
  public void setActiveSpan(final @Nullable ISpan span) {}

  @Override
  public @Nullable ITransaction getTransaction() {
    return null;
  }

  @Override
  public @NotNull BugTrackOptions getOptions() {
    return emptyOptions.getValue();
  }

  @Override
  public @Nullable Boolean isCrashedLastRun() {
    return null;
  }

  @Override
  public void reportFullyDisplayed() {}

  @Override
  public @Nullable TransactionContext continueTrace(
      final @Nullable String bugtrackTrace, final @Nullable List<String> baggageHeaders) {
    return null;
  }

  @Override
  public @Nullable BugTrackTraceHeader getTraceparent() {
    return null;
  }

  @Override
  public @Nullable BaggageHeader getBaggage() {
    return null;
  }

  @Override
  @ApiStatus.Experimental
  public @NotNull BugTrackId captureCheckIn(final @NotNull CheckIn checkIn) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @Nullable RateLimiter getRateLimiter() {
    return null;
  }

  @Override
  public boolean isNoOp() {
    return true;
  }

  @Override
  public @NotNull BugTrackId captureReplay(@NotNull BugTrackReplayEvent replay, @Nullable Hint hint) {
    return BugTrackId.EMPTY_ID;
  }

  @Override
  public @NotNull ILoggerApi logger() {
    return NoOpLoggerApi.getInstance();
  }

  @Override
  public @NotNull IMetricsApi metrics() {
    return NoOpMetricsApi.getInstance();
  }

  @Override
  public @NotNull IFeedbackApi feedback() {
    return NoOpFeedbackApi.getInstance();
  }

  @Override
  public void setAttribute(final @Nullable String key, final @Nullable Object value) {}

  @Override
  public void setAttribute(final @Nullable BugTrackAttribute attribute) {}

  @Override
  public void setAttributes(final @Nullable BugTrackAttributes attributes) {}

  @Override
  public void removeAttribute(final @Nullable String key) {}

  @Override
  public void addFeatureFlag(final @Nullable String flag, final @Nullable Boolean result) {}
}
