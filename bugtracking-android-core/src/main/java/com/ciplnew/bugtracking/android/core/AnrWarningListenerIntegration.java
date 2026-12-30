package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import android.app.ActivityManager;
import android.app.AnrTypes;
import android.app.AnrWarningResult;
import android.content.Context;
import android.os.Build;
import androidx.annotation.RequiresApi;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.InternalIntegration;
import com.ciplnew.bugtracking.internal.InternalServices;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.util.AutoClosableReentrantLock;
import com.ciplnew.bugtracking.util.ExceptionUtils;
import com.ciplnew.bugtracking.util.Objects;
import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Adds an {@code app.anr} breadcrumb for each ANR warning that the system reports through {@link
 * ActivityManager#registerAnrWarningListener} on Android 17 (API 37) and above. The system sends
 * the warning while the ANR timeout is still running, before the app is declared unresponsive.
 */
@RequiresApi(api = Build.VERSION_CODES.CINNAMON_BUN)
public final class AnrWarningListenerIntegration implements InternalIntegration, Closeable {

  private final @NotNull AutoClosableReentrantLock lock = new AutoClosableReentrantLock();
  private final @NotNull Context context;
  private final @NotNull BuildInfoProvider buildInfoProvider;

  private @Nullable BugTrackAndroidOptions options;
  private @Nullable IBugTrackExecutorService executorService;
  private @Nullable AnrWarningBreadcrumbConsumer anrWarningConsumer;
  private boolean isClosed;

  public AnrWarningListenerIntegration(
      final @NotNull Context context, final @NotNull BuildInfoProvider buildInfoProvider) {
    this.context = ContextUtils.getApplicationContext(context);
    this.buildInfoProvider = buildInfoProvider;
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
    Objects.requireNonNull(scopes, "Scopes are required");
    final @NotNull BugTrackAndroidOptions androidOptions =
        Objects.requireNonNull(
            (options instanceof BugTrackAndroidOptions) ? (BugTrackAndroidOptions) options : null,
            "BugTrackAndroidOptions is required");
    this.options = androidOptions;
    this.executorService = services.getExecutorService();

    androidOptions
        .getLogger()
        .log(
            BugTrackLevel.DEBUG,
            "enableAnrWarningBreadcrumbs enabled: %s",
            androidOptions.isEnableAnrWarningBreadcrumbs());

    if (androidOptions.isEnableAnrWarningBreadcrumbs()) {
      scheduleRegisterAnrWarningListener(scopes, androidOptions, services.getExecutorService());
    }
  }

  /**
   * {@link ActivityManager#registerAnrWarningListener} is a binder call, so it must not run on the
   * caller's thread — {@link #register} is driven from {@code BugTrack.init} on the main thread.
   */
  @SuppressWarnings("FutureReturnValueIgnored")
  private void scheduleRegisterAnrWarningListener(
      final @NotNull IScopes scopes,
      final @NotNull BugTrackAndroidOptions options,
      final @NotNull IBugTrackExecutorService executorService) {
    if (buildInfoProvider.getSdkInfoVersion() < Build.VERSION_CODES.CINNAMON_BUN) {
      options
          .getLogger()
          .log(BugTrackLevel.DEBUG, "ANR warning listener needs Android API 37 and above.");
      return;
    }

    try {
      executorService.submit(() -> registerAnrWarningListener(context, scopes, options));
      addIntegrationToSdkVersion("AnrWarningListener");
    } catch (RejectedExecutionException e) {
      options
          .getLogger()
          .log(
              BugTrackLevel.WARNING,
              "Failed to submit the ANR warning listener registration to the executor service.",
              e);
    }
  }

  private void scheduleUnregisterAnrWarningListener() {
    final @Nullable BugTrackAndroidOptions options = this.options;
    final @Nullable IBugTrackExecutorService executorService = this.executorService;
    if (options == null || executorService == null) {
      return;
    }

    // unregisterAnrWarningListener is idempotent, so running it twice after a dropped task is
    // harmless, whereas never running it would leak the listener for the process lifetime.
    try {
      final @NotNull Future<?> future =
          executorService.submit(() -> unregisterAnrWarningListener(options));
      if (future.isCancelled()) {
        unregisterAnrWarningListener(options);
      }
    } catch (RejectedExecutionException e) {
      unregisterAnrWarningListener(options);
    }
  }

  /** Runs on the executor service. Guarded by {@link #scheduleRegisterAnrWarningListener}. */
  private void registerAnrWarningListener(
      final @NotNull Context context,
      final @NotNull IScopes scopes,
      final @NotNull BugTrackAndroidOptions options) {
    final @Nullable ActivityManager activityManager =
        (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
    if (activityManager == null) {
      options
          .getLogger()
          .log(
              BugTrackLevel.INFO,
              "ActivityManager is not available, ANR warning listener not installed.");
      return;
    }

    final @NotNull AnrWarningBreadcrumbConsumer consumer = new AnrWarningBreadcrumbConsumer(scopes);

    try (final IBugTrackLifecycleToken ignored = lock.acquire()) {
      if (isClosed || anrWarningConsumer != null) {
        return;
      }
    }

    // The binder call runs without the lock, so that close() never waits for the system.
    try {
      activityManager.registerAnrWarningListener(Runnable::run, consumer);
    } catch (RuntimeException e) {
      // Broad catch, because a call into the system server can throw any RuntimeException. On
      // failure the listener is not installed, so no app.anr breadcrumbs are recorded.
      ExceptionUtils.rethrowIfFatal(e);
      options
          .getLogger()
          .log(BugTrackLevel.WARNING, "Failed to register the ANR warning listener.", e);
      return;
    }

    final boolean closedDuringRegistration;
    try (final IBugTrackLifecycleToken ignored = lock.acquire()) {
      closedDuringRegistration = isClosed;
      if (!closedDuringRegistration) {
        anrWarningConsumer = consumer;
      }
    }
    if (closedDuringRegistration) {
      consumer.detach();
      unregisterAnrWarningListener(activityManager, consumer, options);
      return;
    }

    options.getLogger().log(BugTrackLevel.DEBUG, "ANR warning listener installed.");
  }

  private void unregisterAnrWarningListener(final @NotNull BugTrackAndroidOptions options) {
    final @Nullable Consumer<AnrWarningResult> consumerRef;
    try (final IBugTrackLifecycleToken ignored = lock.acquire()) {
      consumerRef = anrWarningConsumer;
      anrWarningConsumer = null;
    }

    if (consumerRef == null) {
      return;
    }

    final @Nullable ActivityManager activityManager =
        (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
    if (activityManager == null) {
      options
          .getLogger()
          .log(
              BugTrackLevel.INFO,
              "ActivityManager is not available, ANR warning listener not unregistered.");
      return;
    }
    unregisterAnrWarningListener(activityManager, consumerRef, options);
  }

  private static void unregisterAnrWarningListener(
      final @NotNull ActivityManager activityManager,
      final @NotNull Consumer<AnrWarningResult> consumer,
      final @NotNull BugTrackAndroidOptions options) {
    try {
      activityManager.unregisterAnrWarningListener(consumer);
    } catch (RuntimeException e) {
      // Broad catch, because a call into the system server can throw any RuntimeException. On
      // failure the listener stays registered until the process ends.
      ExceptionUtils.rethrowIfFatal(e);
      options
          .getLogger()
          .log(BugTrackLevel.WARNING, "Failed to unregister the ANR warning listener.", e);
    }
  }

  static @NotNull Breadcrumb createAnrBreadcrumb(final @NotNull AnrWarningResult result) {
    final Breadcrumb breadcrumb = new Breadcrumb();
    breadcrumb.setType("system");
    breadcrumb.setCategory("app.anr");
    breadcrumb.setLevel(BugTrackLevel.WARNING);
    breadcrumb.setMessage("ANR warning");
    breadcrumb.setData("anr_type", getAnrTypeName(result.getAnrType()));
    breadcrumb.setData("anr_id", result.getAnrId());
    breadcrumb.setData("timeout_ms", result.getTimeoutMillis());
    breadcrumb.setData("consumed_ms", result.getConsumedMillis());
    // The system already strips sensitive data: a broadcast ANR describes its Intent with
    // Intent.toString(), which redacts the data URI (Uri.toSafeString()) and omits extra values.
    // The system leaves this empty for some ANR types, so do not carry a blank value.
    final @Nullable String description = result.getDescription();
    if (description != null && !description.isEmpty()) {
      breadcrumb.setData("description", description);
    }
    return breadcrumb;
  }

  static @NotNull String getAnrTypeName(final int anrType) {
    switch (anrType) {
      case AnrTypes.ANR_TYPE_OTHER:
        return "other";
      case AnrTypes.ANR_TYPE_INPUT_DISPATCH_NO_FOCUSED_WINDOW:
        return "input_dispatch_no_focused_window";
      case AnrTypes.ANR_TYPE_INPUT_DISPATCH:
        return "input_dispatch";
      case AnrTypes.ANR_TYPE_BROADCAST_OF_INTENT:
        return "broadcast_of_intent";
      case AnrTypes.ANR_TYPE_START_FOREGROUND_SERVICE:
        return "start_foreground_service";
      case AnrTypes.ANR_TYPE_EXECUTE_SERVICE:
        return "execute_service";
      case AnrTypes.ANR_TYPE_CONTENT_PROVIDER_NOT_RESPONDING:
        return "content_provider_not_responding";
      case AnrTypes.ANR_TYPE_APP_TRIGGERED:
        return "app_triggered";
      case AnrTypes.ANR_TYPE_FOREGROUND_SHORT_SERVICE_TIMEOUT:
        return "foreground_short_service_timeout";
      case AnrTypes.ANR_TYPE_JOB_SERVICE_START:
        return "job_service_start";
      case AnrTypes.ANR_TYPE_APPLICATION_START:
        return "application_start";
      default:
        return "unknown (" + anrType + ")";
    }
  }

  static final class AnrWarningBreadcrumbConsumer implements Consumer<AnrWarningResult> {
    private volatile @Nullable IScopes scopes;

    AnrWarningBreadcrumbConsumer(final @NotNull IScopes scopes) {
      this.scopes = scopes;
    }

    void detach() {
      scopes = null;
    }

    @Override
    public void accept(final @NotNull AnrWarningResult result) {
      final @Nullable IScopes scopesRef = scopes;
      if (scopesRef != null) {
        scopesRef.addBreadcrumb(createAnrBreadcrumb(result));
      }
    }
  }

  @Override
  public void close() throws IOException {
    try (final IBugTrackLifecycleToken ignored = lock.acquire()) {
      // Set before scheduling the unregister, so a register task that is still queued bails out
      // instead of resurrecting the listener after close.
      isClosed = true;
      // Detached here, not in the unregister task: if executor shutdown drops that task, the
      // system keeps the listener, but it no longer holds the scopes of the closed SDK.
      if (anrWarningConsumer != null) {
        anrWarningConsumer.detach();
      }
    }
    scheduleUnregisterAnrWarningListener();
  }
}
