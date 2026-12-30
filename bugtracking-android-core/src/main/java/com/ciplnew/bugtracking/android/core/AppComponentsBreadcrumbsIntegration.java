package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.TypeCheckHint.ANDROID_CONFIGURATION;
import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.res.Configuration;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.NoOpBugTrackExecutorService;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.android.core.internal.util.Debouncer;
import com.ciplnew.bugtracking.android.core.internal.util.DeviceOrientations;
import com.ciplnew.bugtracking.internal.InternalIntegration;
import com.ciplnew.bugtracking.internal.InternalServices;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.protocol.Device;
import com.ciplnew.bugtracking.util.Objects;
import java.io.Closeable;
import java.io.IOException;
import java.util.Locale;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class AppComponentsBreadcrumbsIntegration
    implements InternalIntegration, Closeable, ComponentCallbacks2 {

  private volatile @NotNull IBugTrackExecutorService executorService =
      NoOpBugTrackExecutorService.getInstance();

  private static final long DEBOUNCE_WAIT_TIME_MS = 60 * 1000;
  // pre-allocate hint to avoid creating it every time for the low memory case
  private static final @NotNull Hint EMPTY_HINT = new Hint();

  private final @NotNull Context context;
  private @Nullable IScopes scopes;
  private @Nullable BugTrackAndroidOptions options;

  private volatile @Nullable Debouncer trimMemoryDebouncer;

  public AppComponentsBreadcrumbsIntegration(final @NotNull Context context) {
    this.context =
        Objects.requireNonNull(ContextUtils.getApplicationContext(context), "Context is required");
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
    this.trimMemoryDebouncer =
        new Debouncer(services.getMonotonicTicker(), DEBOUNCE_WAIT_TIME_MS, 0);

    this.options
        .getLogger()
        .log(
            BugTrackLevel.DEBUG,
            "AppComponentsBreadcrumbsIntegration enabled: %s",
            this.options.isEnableAppComponentBreadcrumbs());

    if (this.options.isEnableAppComponentBreadcrumbs()) {
      try {
        // if its a ContextImpl, registerComponentCallbacks can't be used
        context.registerComponentCallbacks(this);
        options
            .getLogger()
            .log(BugTrackLevel.DEBUG, "AppComponentsBreadcrumbsIntegration installed.");
        addIntegrationToSdkVersion("AppComponentsBreadcrumbs");
      } catch (Throwable e) {
        this.options.setEnableAppComponentBreadcrumbs(false);
        options.getLogger().log(BugTrackLevel.INFO, e, "ComponentCallbacks2 is not available.");
      }
    }
  }

  @Override
  public void close() throws IOException {
    try {
      // if its a ContextImpl, unregisterComponentCallbacks can't be used
      context.unregisterComponentCallbacks(this);
    } catch (Throwable ignored) {
      // fine, might throw on older versions
      if (options != null) {
        options
            .getLogger()
            .log(BugTrackLevel.DEBUG, ignored, "It was not possible to unregisterComponentCallbacks");
      }
    }

    if (options != null) {
      options.getLogger().log(BugTrackLevel.DEBUG, "AppComponentsBreadcrumbsIntegration removed.");
    }
  }

  @SuppressWarnings("deprecation")
  @Override
  public void onConfigurationChanged(@NotNull Configuration newConfig) {
    final long now = System.currentTimeMillis();
    executeInBackground(() -> captureConfigurationChangedBreadcrumb(now, newConfig));
  }

  @SuppressWarnings("deprecation")
  @Override
  public void onLowMemory() {
    // we do this in onTrimMemory below already, this is legacy API (14 or below)
  }

  @Override
  public void onTrimMemory(final int level) {
    if (level < TRIM_MEMORY_BACKGROUND) {
      // only add breadcrumb if TRIM_MEMORY_BACKGROUND, TRIM_MEMORY_MODERATE or
      // TRIM_MEMORY_COMPLETE.
      // Release as much memory as the process can.

      // TRIM_MEMORY_UI_HIDDEN, TRIM_MEMORY_RUNNING_MODERATE, TRIM_MEMORY_RUNNING_LOW and
      // TRIM_MEMORY_RUNNING_CRITICAL.
      // Release any memory that your app doesn't need to run.
      // So they are still not so critical at the point of killing the process.
      // https://developer.android.com/topic/performance/memory
      return;
    }

    final @Nullable Debouncer trimMemoryDebouncer = this.trimMemoryDebouncer;
    if (trimMemoryDebouncer != null && trimMemoryDebouncer.checkForDebounce()) {
      // if we received trim_memory within 1 minute time, ignore this call
      return;
    }

    final long now = System.currentTimeMillis();
    executeInBackground(() -> captureLowMemoryBreadcrumb(now, level));
  }

  private void captureLowMemoryBreadcrumb(final long timeMs, final int level) {
    if (scopes != null) {
      final Breadcrumb breadcrumb = new Breadcrumb(timeMs);
      breadcrumb.setType("system");
      breadcrumb.setCategory("device.event");
      breadcrumb.setMessage("Low memory");
      breadcrumb.setData("action", "LOW_MEMORY");
      breadcrumb.setData("level", level);
      breadcrumb.setLevel(BugTrackLevel.WARNING);
      scopes.addBreadcrumb(breadcrumb, EMPTY_HINT);
    }
  }

  private void captureConfigurationChangedBreadcrumb(
      final long timeMs, final @NotNull Configuration newConfig) {
    if (scopes != null) {
      final Device.DeviceOrientation deviceOrientation =
          DeviceOrientations.getOrientation(context.getResources().getConfiguration().orientation);

      String orientation;
      if (deviceOrientation != null) {
        orientation = deviceOrientation.name().toLowerCase(Locale.ROOT);
      } else {
        orientation = "undefined";
      }

      final Breadcrumb breadcrumb = new Breadcrumb(timeMs);
      breadcrumb.setType("navigation");
      breadcrumb.setCategory("device.orientation");
      breadcrumb.setData("position", orientation);
      breadcrumb.setLevel(BugTrackLevel.INFO);

      final Hint hint = new Hint();
      hint.set(ANDROID_CONFIGURATION, newConfig);

      scopes.addBreadcrumb(breadcrumb, hint);
    }
  }

  @SuppressWarnings("FutureReturnValueIgnored")
  private void executeInBackground(final @NotNull Runnable runnable) {
    if (options != null) {
      try {
        executorService.submit(runnable);
      } catch (Throwable t) {
        options
            .getLogger()
            .log(BugTrackLevel.ERROR, t, "Failed to submit app components breadcrumb task");
      }
    }
  }
}
