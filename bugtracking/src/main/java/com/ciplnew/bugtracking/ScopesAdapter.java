package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.logger.ILoggerApi;
import com.ciplnew.bugtracking.metrics.IMetricsApi;
import com.ciplnew.bugtracking.protocol.Feedback;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import com.ciplnew.bugtracking.protocol.User;
import com.ciplnew.bugtracking.transport.RateLimiter;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ScopesAdapter implements IScopes {

  private static final ScopesAdapter INSTANCE = new ScopesAdapter();

  private ScopesAdapter() {}

  public static ScopesAdapter getInstance() {
    return INSTANCE;
  }

  @Override
  public boolean isEnabled() {
    return BugTrack.isEnabled();
  }

  @Override
  public @NotNull BugTrackId captureEvent(@NotNull BugTrackEvent event, @Nullable Hint hint) {
    return BugTrack.captureEvent(event, hint);
  }

  @Override
  public @NotNull BugTrackId captureEvent(
      @NotNull BugTrackEvent event, @Nullable Hint hint, @NotNull ScopeCallback callback) {
    return BugTrack.captureEvent(event, hint, callback);
  }

  @Override
  public @NotNull BugTrackId captureMessage(@NotNull String message, @NotNull BugTrackLevel level) {
    return BugTrack.captureMessage(message, level);
  }

  @Override
  public @NotNull BugTrackId captureMessage(
      @NotNull String message, @NotNull BugTrackLevel level, @NotNull ScopeCallback callback) {
    return BugTrack.captureMessage(message, level, callback);
  }

  @Override
  public @NotNull BugTrackId captureFeedback(@NotNull Feedback feedback) {
    return BugTrack.feedback().capture(feedback);
  }

  @Override
  public @NotNull BugTrackId captureFeedback(@NotNull Feedback feedback, @Nullable Hint hint) {
    return BugTrack.feedback().capture(feedback, hint);
  }

  @Override
  public @NotNull BugTrackId captureFeedback(
      @NotNull Feedback feedback, @Nullable Hint hint, @Nullable ScopeCallback callback) {
    return BugTrack.feedback().capture(feedback, hint, callback);
  }

  @HybridSdkApi
  @ApiStatus.Internal
  @Override
  public @NotNull BugTrackId captureEnvelope(@NotNull BugTrackEnvelope envelope, @Nullable Hint hint) {
    return BugTrack.getCurrentScopes().captureEnvelope(envelope, hint);
  }

  @Override
  public @NotNull BugTrackId captureException(@NotNull Throwable throwable, @Nullable Hint hint) {
    return BugTrack.captureException(throwable, hint);
  }

  @Override
  public @NotNull BugTrackId captureException(
      @NotNull Throwable throwable, @Nullable Hint hint, @NotNull ScopeCallback callback) {
    return BugTrack.captureException(throwable, hint, callback);
  }

  @Deprecated
  @Override
  public void captureUserFeedback(@NotNull UserFeedback userFeedback) {
    BugTrack.captureUserFeedback(userFeedback);
  }

  @Override
  public void startSession() {
    BugTrack.startSession();
  }

  @Override
  public void endSession() {
    BugTrack.endSession();
  }

  @Override
  public void close(final boolean isRestarting) {
    BugTrack.close();
  }

  @Override
  public void close() {
    BugTrack.close();
  }

  @Override
  public void addBreadcrumb(@NotNull Breadcrumb breadcrumb, @Nullable Hint hint) {
    BugTrack.addBreadcrumb(breadcrumb, hint);
  }

  @Override
  public void addBreadcrumb(final @NotNull Breadcrumb breadcrumb) {
    addBreadcrumb(breadcrumb, new Hint());
  }

  @Override
  public void setLevel(@Nullable BugTrackLevel level) {
    BugTrack.setLevel(level);
  }

  @Override
  public void setTransaction(@Nullable String transaction) {
    BugTrack.setTransaction(transaction);
  }

  @Override
  public void setUser(@Nullable User user) {
    BugTrack.setUser(user);
  }

  @Override
  public void setFingerprint(@NotNull List<String> fingerprint) {
    BugTrack.setFingerprint(fingerprint);
  }

  @Override
  public void clearBreadcrumbs() {
    BugTrack.clearBreadcrumbs();
  }

  @Override
  public void setTag(@Nullable String key, @Nullable String value) {
    BugTrack.setTag(key, value);
  }

  @Override
  public void removeTag(@Nullable String key) {
    BugTrack.removeTag(key);
  }

  @Override
  public void setExtra(@Nullable String key, @Nullable String value) {
    BugTrack.setExtra(key, value);
  }

  @Override
  public void removeExtra(@Nullable String key) {
    BugTrack.removeExtra(key);
  }

  @Override
  public @NotNull BugTrackId getLastEventId() {
    return BugTrack.getLastEventId();
  }

  @Override
  public @NotNull IBugTrackLifecycleToken pushScope() {
    return BugTrack.pushScope();
  }

  @Override
  public @NotNull IBugTrackLifecycleToken pushIsolationScope() {
    return BugTrack.pushIsolationScope();
  }

  /**
   * @deprecated please call {@link IBugTrackLifecycleToken#close()} on the token returned by {@link
   *     IScopes#pushScope()} or {@link IScopes#pushIsolationScope()} instead.
   */
  @Override
  @Deprecated
  public void popScope() {
    BugTrack.popScope();
  }

  @Override
  public void withScope(@NotNull ScopeCallback callback) {
    BugTrack.withScope(callback);
  }

  @Override
  public void withIsolationScope(@NotNull ScopeCallback callback) {
    BugTrack.withIsolationScope(callback);
  }

  @Override
  public void configureScope(@Nullable ScopeType scopeType, @NotNull ScopeCallback callback) {
    BugTrack.configureScope(scopeType, callback);
  }

  @Override
  public void bindClient(@NotNull IBugTrackClient client) {
    BugTrack.bindClient(client);
  }

  @Override
  public boolean isHealthy() {
    return BugTrack.isHealthy();
  }

  @Override
  public void flush(long timeoutMillis) {
    BugTrack.flush(timeoutMillis);
  }

  /**
   * @deprecated please use {@link IScopes#forkedScopes(String)} or {@link
   *     IScopes#forkedCurrentScope(String)} instead.
   */
  @Deprecated
  @Override
  @SuppressWarnings("deprecation")
  public @NotNull IHub clone() {
    return BugTrack.getCurrentScopes().clone();
  }

  @Override
  public @NotNull IScopes forkedScopes(@NotNull String creator) {
    return BugTrack.forkedScopes(creator);
  }

  @Override
  public @NotNull IScopes forkedCurrentScope(@NotNull String creator) {
    return BugTrack.forkedCurrentScope(creator);
  }

  @Override
  public @NotNull IScopes forkedRootScopes(final @NotNull String creator) {
    return BugTrack.forkedRootScopes(creator);
  }

  @Override
  public @NotNull IBugTrackLifecycleToken makeCurrent() {
    return NoOpScopesLifecycleToken.getInstance();
  }

  @HybridSdkApi
  @Override
  @ApiStatus.Internal
  public @NotNull IScope getScope() {
    return BugTrack.getCurrentScopes().getScope();
  }

  @HybridSdkApi
  @Override
  @ApiStatus.Internal
  public @NotNull IScope getIsolationScope() {
    return BugTrack.getCurrentScopes().getIsolationScope();
  }

  @HybridSdkApi
  @Override
  @ApiStatus.Internal
  public @NotNull IScope getGlobalScope() {
    return BugTrack.getGlobalScope();
  }

  @Override
  public @Nullable IScopes getParentScopes() {
    return BugTrack.getCurrentScopes().getParentScopes();
  }

  @Override
  public boolean isAncestorOf(final @Nullable IScopes otherScopes) {
    return BugTrack.getCurrentScopes().isAncestorOf(otherScopes);
  }

  @ApiStatus.Internal
  @Override
  public @NotNull BugTrackId captureTransaction(
      @NotNull BugTrackTransaction transaction,
      @Nullable TraceContext traceContext,
      @Nullable Hint hint,
      @Nullable ProfilingTraceData profilingTraceData) {
    return BugTrack.getCurrentScopes()
        .captureTransaction(transaction, traceContext, hint, profilingTraceData);
  }

  @Override
  public @NotNull BugTrackId captureProfileChunk(@NotNull ProfileChunk profileChunk) {
    return BugTrack.getCurrentScopes().captureProfileChunk(profileChunk);
  }

  @Override
  public @NotNull ITransaction startTransaction(
      @NotNull TransactionContext transactionContext,
      @NotNull TransactionOptions transactionOptions) {
    return BugTrack.startTransaction(transactionContext, transactionOptions);
  }

  @Override
  public void startProfiler() {
    BugTrack.startProfiler();
  }

  @Override
  public void stopProfiler() {
    BugTrack.stopProfiler();
  }

  @ApiStatus.Internal
  @Override
  public void setSpanContext(
      final @NotNull Throwable throwable,
      final @NotNull ISpan span,
      final @NotNull String transactionName) {
    BugTrack.getCurrentScopes().setSpanContext(throwable, span, transactionName);
  }

  @Override
  public @Nullable ISpan getSpan() {
    return BugTrack.getCurrentScopes().getSpan();
  }

  @Override
  public void setActiveSpan(final @Nullable ISpan span) {
    BugTrack.getCurrentScopes().setActiveSpan(span);
  }

  @Override
  @ApiStatus.Internal
  public @Nullable ITransaction getTransaction() {
    return BugTrack.getCurrentScopes().getTransaction();
  }

  @Override
  public @NotNull BugTrackOptions getOptions() {
    return BugTrack.getCurrentScopes().getOptions();
  }

  @Override
  public @Nullable Boolean isCrashedLastRun() {
    return BugTrack.isCrashedLastRun();
  }

  @Override
  public void reportFullyDisplayed() {
    BugTrack.reportFullyDisplayed();
  }

  @Override
  public @Nullable TransactionContext continueTrace(
      final @Nullable String bugtrackTrace, final @Nullable List<String> baggageHeaders) {
    return BugTrack.continueTrace(bugtrackTrace, baggageHeaders);
  }

  @Override
  public @Nullable BugTrackTraceHeader getTraceparent() {
    return BugTrack.getTraceparent();
  }

  @Override
  public @Nullable BaggageHeader getBaggage() {
    return BugTrack.getBaggage();
  }

  @Override
  @ApiStatus.Experimental
  public @NotNull BugTrackId captureCheckIn(final @NotNull CheckIn checkIn) {
    return BugTrack.captureCheckIn(checkIn);
  }

  @ApiStatus.Internal
  @Override
  public @Nullable RateLimiter getRateLimiter() {
    return BugTrack.getCurrentScopes().getRateLimiter();
  }

  @Override
  public @NotNull BugTrackId captureReplay(@NotNull BugTrackReplayEvent replay, @Nullable Hint hint) {
    return BugTrack.getCurrentScopes().captureReplay(replay, hint);
  }

  @Override
  public @NotNull ILoggerApi logger() {
    return BugTrack.getCurrentScopes().logger();
  }

  @Override
  public @NotNull IMetricsApi metrics() {
    return BugTrack.getCurrentScopes().metrics();
  }

  @Override
  public @NotNull IFeedbackApi feedback() {
    return BugTrack.getCurrentScopes().feedback();
  }

  @Override
  public void setAttribute(final @Nullable String key, final @Nullable Object value) {
    BugTrack.setAttribute(key, value);
  }

  @Override
  public void setAttribute(final @Nullable BugTrackAttribute attribute) {
    BugTrack.setAttribute(attribute);
  }

  @Override
  public void setAttributes(final @Nullable BugTrackAttributes attributes) {
    BugTrack.setAttributes(attributes);
  }

  @Override
  public void removeAttribute(final @Nullable String key) {
    BugTrack.removeAttribute(key);
  }

  @Override
  public void addFeatureFlag(final @Nullable String flag, final @Nullable Boolean result) {
    BugTrack.addFeatureFlag(flag, result);
  }
}
