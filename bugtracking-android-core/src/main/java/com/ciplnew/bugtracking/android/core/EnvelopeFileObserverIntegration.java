package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.ISerializer;
import com.ciplnew.bugtracking.NoOpBugTrackExecutorService;
import com.ciplnew.bugtracking.OutboxSender;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.InternalIntegration;
import com.ciplnew.bugtracking.internal.InternalServices;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import com.ciplnew.bugtracking.util.FileUtils;
import com.ciplnew.bugtracking.util.Objects;
import java.io.Closeable;
import java.io.File;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/** Watches the envelope dir. and send them (events) over. */
public abstract class EnvelopeFileObserverIntegration implements InternalIntegration, Closeable {

  private volatile @NotNull IBugTrackExecutorService executorService =
      NoOpBugTrackExecutorService.getInstance();
  private @Nullable EnvelopeFileObserver observer;
  private @Nullable ILogger logger;
  private boolean isClosed = false;
  protected final @NotNull AutoClosableReentrantLock startLock = new AutoClosableReentrantLock();

  public static @NotNull EnvelopeFileObserverIntegration getOutboxFileObserver() {
    return new OutboxEnvelopeFileObserverIntegration();
  }

  /**
   * @deprecated the SDK registers this integration with its internal services; registering it
   *     without them will stop working in 9.0.
   */
  @Deprecated
  @Override
  public final void register(final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    register(scopes, options, LegacyOptionsBridge.servicesOf(options));
  }

  @Override
  @SuppressWarnings("FutureReturnValueIgnored")
  public final void register(
      final @NotNull IScopes scopes,
      final @NotNull BugTrackOptions options,
      final @NotNull InternalServices services) {
    this.executorService = services.getExecutorService();
    Objects.requireNonNull(scopes, "Scopes are required");
    Objects.requireNonNull(options, "BugTrackOptions is required");

    logger = options.getLogger();

    final String path = getPath(options);
    if (path == null) {
      logger.log(
          BugTrackLevel.WARNING,
          "Null given as a path to EnvelopeFileObserverIntegration. Nothing will be registered.");
    } else {
      logger.log(
          BugTrackLevel.DEBUG, "Registering EnvelopeFileObserverIntegration for path: %s", path);

      try {
        executorService.submit(() -> {
          try (final @NotNull IBugTrackLifecycleToken ignored = startLock.acquire()) {
            if (!isClosed) {
              startOutboxSender(scopes, options, options.getSerializer(), path);
            }
          }
        });
      } catch (Throwable e) {
        logger.log(
            BugTrackLevel.DEBUG,
            "Failed to start EnvelopeFileObserverIntegration on executor thread.",
            e);
      }
    }
  }

  private void startOutboxSender(
      final @NotNull IScopes scopes,
      final @NotNull BugTrackOptions options,
      final @NotNull ISerializer serializer,
      final @NotNull String path) {
    // Create the outbox dir here (on the executor) so the observer can watch it for envelopes
    // written by hybrid SDKs, instead of blocking BugTrack.init on the mkdirs.
    if (!FileUtils.createDirectory(new File(path))) {
      options.getLogger().log(BugTrackLevel.ERROR, "Failed to create outbox dir %s", path);
    }

    final OutboxSender outboxSender =
        new OutboxSender(
            scopes,
            options.getEnvelopeReader(),
            serializer,
            options.getLogger(),
            options.getFlushTimeoutMillis(),
            options.getMaxQueueSize());

    observer =
        new EnvelopeFileObserver(
            path, outboxSender, options.getLogger(), options.getFlushTimeoutMillis());
    try {
      observer.startWatching();
      options.getLogger().log(BugTrackLevel.DEBUG, "EnvelopeFileObserverIntegration installed.");
      addIntegrationToSdkVersion("EnvelopeFileObserver");
    } catch (Throwable e) {
      // it could throw eg NoSuchFileException or NullPointerException
      options
          .getLogger()
          .log(BugTrackLevel.ERROR, "Failed to initialize EnvelopeFileObserverIntegration.", e);
    }
  }

  @Override
  public void close() {
    try (final @NotNull IBugTrackLifecycleToken ignored = startLock.acquire()) {
      isClosed = true;
    }
    if (observer != null) {
      observer.stopWatching();

      if (logger != null) {
        logger.log(BugTrackLevel.DEBUG, "EnvelopeFileObserverIntegration removed.");
      }
    }
  }

  @TestOnly
  abstract @Nullable String getPath(final @NotNull BugTrackOptions options);

  private static final class OutboxEnvelopeFileObserverIntegration
      extends EnvelopeFileObserverIntegration {

    @Override
    protected @Nullable String getPath(final @NotNull BugTrackOptions options) {
      return options.getOutboxPath();
    }
  }
}
