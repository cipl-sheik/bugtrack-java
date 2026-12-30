package com.ciplnew.bugtracking;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import com.ciplnew.bugtracking.util.Objects;
import java.io.Closeable;
import java.io.IOException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;
import org.jetbrains.annotations.VisibleForTesting;

/** Registers hook that flushes {@link Scopes} when main thread shuts down. */
public final class ShutdownHookIntegration implements Integration, Closeable {

  private final @NotNull Runtime runtime;

  private @Nullable Thread thread;

  @TestOnly
  public ShutdownHookIntegration(final @NotNull Runtime runtime) {
    this.runtime = Objects.requireNonNull(runtime, "Runtime is required");
  }

  public ShutdownHookIntegration() {
    this(Runtime.getRuntime());
  }

  @Override
  public void register(final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    Objects.requireNonNull(scopes, "Scopes are required");
    Objects.requireNonNull(options, "BugTrackOptions is required");

    if (options.isEnableShutdownHook()) {
      thread =
          new Thread(() -> scopes.flush(options.getFlushTimeoutMillis()), "bugtrack-shutdownhook");
      handleShutdownInProgress(() -> {
        runtime.addShutdownHook(thread);
        options.getLogger().log(BugTrackLevel.DEBUG, "ShutdownHookIntegration installed.");
        addIntegrationToSdkVersion("ShutdownHook");
      });
    } else {
      options.getLogger().log(BugTrackLevel.INFO, "enableShutdownHook is disabled.");
    }
  }

  @Override
  public void close() throws IOException {
    if (thread != null) {
      handleShutdownInProgress(() -> runtime.removeShutdownHook(thread));
    }
  }

  private void handleShutdownInProgress(final @NotNull Runnable runnable) {
    try {
      runnable.run();
    } catch (IllegalStateException e) {
      @Nullable final String message = e.getMessage();
      // https://github.com/openjdk/jdk/blob/09b8a1959771213cb982d062f0a913285e4a0c6e/src/java.base/share/classes/java/lang/ApplicationShutdownHooks.java#L83
      if (message != null
          && (message.equals("Shutdown in progress")
              || message.equals("VM already shutting down"))) {
        // ignore
      } else {
        throw e;
      }
    }
  }

  @VisibleForTesting
  @Nullable
  Thread getHook() {
    return thread;
  }
}
