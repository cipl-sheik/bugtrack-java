package com.ciplnew.bugtracking;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import com.ciplnew.bugtracking.internal.InternalIntegration;
import com.ciplnew.bugtracking.internal.InternalServices;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.transport.RateLimiter;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import com.ciplnew.bugtracking.util.Objects;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Sends cached events over when your App is starting or a network connection is present. */
public final class SendCachedEnvelopeFireAndForgetIntegration
    implements InternalIntegration, IConnectionStatusProvider.IConnectionStatusObserver, Closeable {

  private volatile @NotNull IBugTrackExecutorService executorService =
      NoOpBugTrackExecutorService.getInstance();

  private final @NotNull SendFireAndForgetFactory factory;
  private @Nullable IConnectionStatusProvider connectionStatusProvider;
  private @Nullable IScopes scopes;
  private @Nullable BugTrackOptions options;
  private @Nullable SendFireAndForget sender;
  private final AtomicBoolean isInitialized = new AtomicBoolean(false);
  private final AtomicBoolean isClosed = new AtomicBoolean(false);
  private final @NotNull AutoClosableReentrantLock lock = new AutoClosableReentrantLock();

  public interface SendFireAndForget {
    void send();
  }

  public interface SendFireAndForgetDirPath {
    @Nullable
    String getDirPath();
  }

  public interface SendFireAndForgetFactory {
    @Nullable
    SendFireAndForget create(@NotNull IScopes scopes, @NotNull BugTrackOptions options);

    default boolean hasValidPath(final @Nullable String dirPath, final @NotNull ILogger logger) {
      if (dirPath == null || dirPath.isEmpty()) {
        logger.log(BugTrackLevel.INFO, "No cached dir path is defined in options.");
        return false;
      }
      return true;
    }

    default @NotNull SendFireAndForget processDir(
        final @NotNull DirectoryProcessor directoryProcessor,
        final @NotNull String dirPath,
        final @NotNull ILogger logger) {
      final File dirFile = new File(dirPath);
      return () -> {
        logger.log(BugTrackLevel.DEBUG, "Started processing cached files from %s", dirPath);

        directoryProcessor.processDirectory(dirFile);

        logger.log(BugTrackLevel.DEBUG, "Finished processing cached files from %s", dirPath);
      };
    }
  }

  public SendCachedEnvelopeFireAndForgetIntegration(
      final @NotNull SendFireAndForgetFactory factory) {
    this.factory = Objects.requireNonNull(factory, "SendFireAndForgetFactory is required");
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
    this.options = Objects.requireNonNull(options, "BugTrackOptions is required");

    final String cachedDir = options.getCacheDirPath();
    if (!factory.hasValidPath(cachedDir, options.getLogger())) {
      options.getLogger().log(BugTrackLevel.ERROR, "No cache dir path is defined in options.");
      return;
    }

    options
        .getLogger()
        .log(BugTrackLevel.DEBUG, "SendCachedEventFireAndForgetIntegration installed.");
    addIntegrationToSdkVersion("SendCachedEnvelopeFireAndForget");

    sendCachedEnvelopes(scopes, options);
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

  @SuppressWarnings({"FutureReturnValueIgnored", "NullAway"})
  private void sendCachedEnvelopes(
      final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    try (final @NotNull IBugTrackLifecycleToken ignored = lock.acquire()) {
      executorService.submit(() -> {
        try {
          if (isClosed.get()) {
            options
                .getLogger()
                .log(
                    BugTrackLevel.INFO,
                    "SendCachedEnvelopeFireAndForgetIntegration, not trying to send after closing.");
            return;
          }

          if (!isInitialized.getAndSet(true)) {
            connectionStatusProvider = options.getConnectionStatusProvider();
            connectionStatusProvider.addConnectionStatusObserver(this);

            sender = factory.create(scopes, options);
          }

          // skip run only if we're certainly disconnected
          if (connectionStatusProvider != null
              && connectionStatusProvider.getConnectionStatus()
                  == IConnectionStatusProvider.ConnectionStatus.DISCONNECTED) {
            options
                .getLogger()
                .log(
                    BugTrackLevel.INFO, "SendCachedEnvelopeFireAndForgetIntegration, no connection.");
            return;
          }

          // in case there's rate limiting active, skip processing
          final @Nullable RateLimiter rateLimiter = scopes.getRateLimiter();
          if (rateLimiter != null && rateLimiter.isActiveForCategory(DataCategory.All)) {
            options
                .getLogger()
                .log(
                    BugTrackLevel.INFO,
                    "SendCachedEnvelopeFireAndForgetIntegration, rate limiting active.");
            return;
          }

          if (sender == null) {
            options.getLogger().log(BugTrackLevel.ERROR, "SendFireAndForget factory is null.");
            return;
          }

          sender.send();
        } catch (Throwable e) {
          options.getLogger().log(BugTrackLevel.ERROR, "Failed trying to send cached events.", e);
        }
      });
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
