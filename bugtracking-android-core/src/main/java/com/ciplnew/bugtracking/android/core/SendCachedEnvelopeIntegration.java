package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import com.ciplnew.bugtracking.DataCategory;
import com.ciplnew.bugtracking.IConnectionStatusProvider;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.NoOpBugTrackExecutorService;
import com.ciplnew.bugtracking.SendCachedEnvelopeFireAndForgetIntegration;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.InternalIntegration;
import com.ciplnew.bugtracking.internal.InternalServices;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.transport.RateLimiter;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import com.ciplnew.bugtracking.util.LazyEvaluator;
import com.ciplnew.bugtracking.util.Objects;
import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class SendCachedEnvelopeIntegration
    implements InternalIntegration, IConnectionStatusProvider.IConnectionStatusObserver, Closeable {

  private volatile @NotNull IBugTrackExecutorService executorService =
      NoOpBugTrackExecutorService.getInstance();

  private final @NotNull SendCachedEnvelopeFireAndForgetIntegration.SendFireAndForgetFactory
      factory;
  private final @NotNull LazyEvaluator<Boolean> startupCrashMarkerEvaluator;
  private final @NotNull CountDownLatch priorityFilesProcessed;
  private final AtomicBoolean startupCrashHandled = new AtomicBoolean(false);
  private @Nullable IConnectionStatusProvider connectionStatusProvider;
  private @Nullable IScopes scopes;
  private @Nullable BugTrackAndroidOptions options;
  private @Nullable SendCachedEnvelopeFireAndForgetIntegration.SendFireAndForget sender;
  private final AtomicBoolean isInitialized = new AtomicBoolean(false);
  private final AtomicBoolean isClosed = new AtomicBoolean(false);
  private final @NotNull AutoClosableReentrantLock lock = new AutoClosableReentrantLock();

  public SendCachedEnvelopeIntegration(
      final @NotNull SendCachedEnvelopeFireAndForgetIntegration.SendFireAndForgetFactory factory,
      final @NotNull LazyEvaluator<Boolean> startupCrashMarkerEvaluator) {
    this(factory, startupCrashMarkerEvaluator, new CountDownLatch(1));
  }

  public SendCachedEnvelopeIntegration(
      final @NotNull SendCachedEnvelopeFireAndForgetIntegration.SendFireAndForgetFactory factory,
      final @NotNull LazyEvaluator<Boolean> startupCrashMarkerEvaluator,
      final @NotNull CountDownLatch priorityFilesProcessed) {
    this.factory = Objects.requireNonNull(factory, "SendFireAndForgetFactory is required");
    this.startupCrashMarkerEvaluator = startupCrashMarkerEvaluator;
    this.priorityFilesProcessed =
        Objects.requireNonNull(priorityFilesProcessed, "priorityFilesProcessed is required");
  }

  /**
   * @deprecated the SDK registers this integration with its internal services; registering it
   *     without them will stop working in 9.0.
   */
  @Deprecated
  @Override
  public void register(final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    register(scopes, options, LegacyOptionsBridge.servicesOf(options));
  }

  @Override
  public void register(
      final @NotNull IScopes scopes,
      final @NotNull BugTrackOptions options,
      final @NotNull InternalServices services) {
    this.executorService = services.getExecutorService();
    this.scopes = Objects.requireNonNull(scopes, "Scopes are required");
    this.options =
        Objects.requireNonNull(
            (options instanceof BugTrackAndroidOptions) ? (BugTrackAndroidOptions) options : null,
            "BugTrackAndroidOptions is required");

    final String cachedDir = options.getCacheDirPath();
    if (!factory.hasValidPath(cachedDir, options.getLogger())) {
      options.getLogger().log(BugTrackLevel.ERROR, "No cache dir path is defined in options.");
      return;
    }
    addIntegrationToSdkVersion("SendCachedEnvelope");

    sendCachedEnvelopes(scopes, this.options);
  }

  @Override
  public void close() throws IOException {
    isClosed.set(true);
    if (connectionStatusProvider != null) {
      connectionStatusProvider.removeConnectionStatusObserver(this);
    }
  }

  @Override
  public void onConnectionStatusChanged(
      final @NotNull IConnectionStatusProvider.ConnectionStatus status) {
    if (scopes != null
        && options != null
        && status != IConnectionStatusProvider.ConnectionStatus.DISCONNECTED) {
      sendCachedEnvelopes(scopes, options);
    }
  }

  @SuppressWarnings({"NullAway"})
  private void sendCachedEnvelopes(
      final @NotNull IScopes scopes, final @NotNull BugTrackAndroidOptions options) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      final Future<?> future =
          executorService.submit(() -> {
            try {
              if (isClosed.get()) {
                options
                    .getLogger()
                    .log(
                        BugTrackLevel.INFO,
                        "SendCachedEnvelopeIntegration, not trying to send after closing.");
                return;
              }

              if (!isInitialized.getAndSet(true)) {
                connectionStatusProvider = options.getConnectionStatusProvider();
                connectionStatusProvider.addConnectionStatusObserver(this);

                sender = factory.create(scopes, options);
              }

              if (connectionStatusProvider != null
                  && connectionStatusProvider.getConnectionStatus()
                      == IConnectionStatusProvider.ConnectionStatus.DISCONNECTED) {
                options
                    .getLogger()
                    .log(BugTrackLevel.INFO, "SendCachedEnvelopeIntegration, no connection.");
                return;
              }

              // in case there's rate limiting active, skip processing
              final @Nullable RateLimiter rateLimiter = scopes.getRateLimiter();
              if (rateLimiter != null && rateLimiter.isActiveForCategory(DataCategory.All)) {
                options
                    .getLogger()
                    .log(BugTrackLevel.INFO, "SendCachedEnvelopeIntegration, rate limiting active.");
                return;
              }

              if (sender == null) {
                options
                    .getLogger()
                    .log(BugTrackLevel.ERROR, "SendCachedEnvelopeIntegration factory is null.");
                return;
              }

              sender.send();
            } catch (Throwable e) {
              options.getLogger().log(BugTrackLevel.ERROR, "Failed trying to send cached events.", e);
            } finally {
              priorityFilesProcessed.countDown();
            }
          });

      // startupCrashMarkerEvaluator remains true on subsequent runs, let's ensure we only block on
      // the very first execution (=app start). A cancelled task never runs, so there's nothing to
      // wait for.
      if (startupCrashMarkerEvaluator.getValue()
          && startupCrashHandled.compareAndSet(false, true)
          && !future.isCancelled()) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Startup Crash marker exists, blocking flush.");
        try {
          if (!priorityFilesProcessed.await(
              options.getStartupCrashFlushTimeoutMillis(), TimeUnit.MILLISECONDS)) {
            options
                .getLogger()
                .log(
                    BugTrackLevel.DEBUG, "Synchronous send timed out, continuing in the background.");
          }
        } catch (InterruptedException e) {
          // We don't own the calling thread, so keep its interrupt for the code that does
          Thread.currentThread().interrupt();
          options
              .getLogger()
              .log(
                  BugTrackLevel.DEBUG, "Synchronous send interrupted, continuing in the background.");
        }
      }
      options.getLogger().log(BugTrackLevel.DEBUG, "SendCachedEnvelopeIntegration installed.");
    } catch (RejectedExecutionException e) {
      options
          .getLogger()
          .log(
              BugTrackLevel.ERROR,
              "Failed to call the executor. Cached events will not be sent. Did you call BugTrack.close()?",
              e);
    } catch (Throwable e) {
      options
          .getLogger()
          .log(BugTrackLevel.ERROR, "Failed to call the executor. Cached events will not be sent", e);
    }
  }
}
