package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import android.os.Looper;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.DateUtils;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackExceptionFactory;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.BugTrackStackTraceFactory;
import com.ciplnew.bugtracking.android.core.anr.AggregatedStackTrace;
import com.ciplnew.bugtracking.android.core.anr.AnrCulpritEventHelper;
import com.ciplnew.bugtracking.android.core.anr.AnrCulpritIdentifier;
import com.ciplnew.bugtracking.android.core.anr.AnrStackTrace;
import com.ciplnew.bugtracking.android.core.hang.HangManager;
import com.ciplnew.bugtracking.android.core.hang.HangRecord;
import com.ciplnew.bugtracking.android.core.hang.HangRecordingListener;
import com.ciplnew.bugtracking.android.core.hang.HangRecordingRequest;
import com.ciplnew.bugtracking.android.core.internal.util.AndroidThreadChecker;
import com.ciplnew.bugtracking.exception.ExceptionMechanismException;
import com.ciplnew.bugtracking.internal.hints.NonErrored;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.protocol.BugTrackException;
import com.ciplnew.bugtracking.protocol.BugTrackThread;
import com.ciplnew.bugtracking.util.HintUtils;
import com.ciplnew.bugtracking.util.Objects;
import com.ciplnew.bugtracking.util.BugTrackRandom;
import java.io.Closeable;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Reports main-thread hangs that recover as non-fatal ANR events: the main thread runs again, or
 * the app goes to the background. A hang that does not recover, for example because the process is
 * killed, is left to the fatal ANR path.
 *
 * <p>Subscribes to the {@link HangManager} of the options for the SDK lifetime, and draws the
 * sample rate at each hang. Installed from Android 11 (API 30); below that, {@link AnrIntegration}
 * reports the same hangs.
 *
 * <p>Enable via {@link BugTrackAndroidOptions#setNonFatalAnrSampleRate(Double)} or the {@code
 * com.ciplnew.bugtracking.anr.non-fatal.sample-rate} manifest metadata.
 */
@ApiStatus.Internal
public final class NonFatalAnrIntegration implements Integration, Closeable {

  private final @NotNull AtomicReference<HangManager> subscribedManager = new AtomicReference<>();
  private final @NotNull AtomicReference<HangRecordingListener> subscription =
      new AtomicReference<>();

  @Override
  public void register(final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    final @NotNull BugTrackAndroidOptions androidOptions =
        Objects.requireNonNull(
            (options instanceof BugTrackAndroidOptions) ? (BugTrackAndroidOptions) options : null,
            "BugTrackAndroidOptions is required");
    if (!androidOptions.isAnrEnabled() || !androidOptions.isNonFatalAnrEnabled()) {
      return;
    }
    final @NotNull ILogger logger = options.getLogger();
    final @Nullable HangManager manager = androidOptions.getHangManager();
    if (manager == null) {
      logger.log(BugTrackLevel.WARNING, "Non-fatal ANR is enabled but there is no hang manager");
      return;
    }
    if (!subscribedManager.compareAndSet(null, manager)) {
      return;
    }
    final @NotNull HangRecordingListener listener = new Reporter(scopes, androidOptions);
    subscription.set(listener);
    manager.subscribe(listener);
    addIntegrationToSdkVersion("NonFatalAnr");
  }

  @Override
  public void close() throws IOException {
    final @Nullable HangManager manager = subscribedManager.getAndSet(null);
    final @Nullable HangRecordingListener listener = subscription.getAndSet(null);
    if (manager != null && listener != null) {
      manager.unsubscribe(listener);
    }
  }

  private static final class Reporter implements HangRecordingListener {

    private final @NotNull IScopes scopes;
    private final @NotNull BugTrackAndroidOptions options;
    private final @NotNull BugTrackExceptionFactory exceptionFactory;

    Reporter(final @NotNull IScopes scopes, final @NotNull BugTrackAndroidOptions options) {
      this.scopes = scopes;
      this.options = options;
      this.exceptionFactory = new BugTrackExceptionFactory(new BugTrackStackTraceFactory(options));
    }

    @Override
    public @Nullable HangRecordingRequest onHangStarted() {
      final @Nullable Double sampleRate = options.getNonFatalAnrSampleRate();
      if (sampleRate != null && BugTrackRandom.current().nextDouble() < sampleRate) {
        return new HangRecordingRequest(true, false);
      }
      return null;
    }

    @Override
    public void onHangRecorded(final @NotNull HangRecord record) {
      if (record.getDurationMs() < options.getNonFatalAnrThresholdMs()) {
        return;
      }
      final long endTimestampMs = record.getStartTimestampMs() + record.getDurationMs();
      scopes.captureEvent(
          buildEvent(record, endTimestampMs),
          HintUtils.createWithTypeCheckHint(new NonFatalAnrHint()));

      final @NotNull Breadcrumb breadcrumb = new Breadcrumb();
      breadcrumb.setCategory("anr");
      breadcrumb.setType("error");
      breadcrumb.setLevel(BugTrackLevel.WARNING);
      breadcrumb.setMessage("Non-fatal ANR");
      breadcrumb.setData("duration_ms", record.getDurationMs());
      scopes.addBreadcrumb(breadcrumb);
    }

    private @NotNull BugTrackEvent buildEvent(
        final @NotNull HangRecord record, final long endTimestampMs) {
      final @NotNull List<AnrStackTrace> samples = record.getStackTraces();
      final @Nullable AggregatedStackTrace culprit =
          samples.isEmpty() ? null : AnrCulpritIdentifier.identify(samples);

      final @NotNull Mechanism mechanism = new Mechanism();
      mechanism.setType("NonFatalAnr");
      mechanism.setHandled(true);

      final @NotNull StackTraceElement[] stack =
          culprit == null ? new StackTraceElement[0] : culprit.getStack();
      final @NotNull String message =
          stack.length == 0 ? "Non-fatal ANR" : "Non-fatal ANR in " + stack[0].getClassName();
      final @NotNull List<BugTrackException> exceptions =
          exceptionFactory.getBugTrackExceptions(
              new ExceptionMechanismException(
                  mechanism, new NonFatalAnr(message, stack), null, false));
      final long mainThreadId =
          AndroidThreadChecker.getThreadId(Looper.getMainLooper().getThread());
      for (final @NotNull BugTrackException exception : exceptions) {
        exception.setThreadId(mainThreadId);
      }

      final @NotNull BugTrackEvent event = new BugTrackEvent(DateUtils.getDateTime(endTimestampMs));
      event.setLevel(BugTrackLevel.WARNING);
      event.setExceptions(exceptions);
      event.setThreads(Arrays.asList(mainThread(mainThreadId, culprit, exceptions)));

      final @NotNull Map<String, Object> context = new HashMap<>();
      context.put("duration_ms", record.getDurationMs());
      context.put("sample_count", samples.size());
      event.getContexts().put("non_fatal_anr", context);

      // An exception without a stack has no frames either, but it is not a system-only stack.
      if (culprit != null
          && options.isEnableAnrFingerprinting()
          && AnrCulpritEventHelper.hasOnlySystemFrames(exceptions)) {
        event.setFingerprints(Arrays.asList("system-frames-only-anr", "non-fatal-anr"));
      } else {
        event.setFingerprints(Arrays.asList("{{ default }}", "non-fatal-anr"));
      }
      return event;
    }

    private static @NotNull BugTrackThread mainThread(
        final long mainThreadId,
        final @Nullable AggregatedStackTrace culprit,
        final @NotNull List<BugTrackException> exceptions) {
      final @NotNull BugTrackThread thread = new BugTrackThread();
      thread.setId(mainThreadId);
      thread.setName("main");
      thread.setCurrent(true);
      thread.setMain(true);
      if (culprit != null) {
        thread.setStacktrace(exceptions.get(0).getStacktrace());
        final @Nullable Thread.State state = culprit.getState();
        if (state != null) {
          thread.setState(state.name());
        }
      }
      return thread;
    }
  }

  /** A non-fatal ANR is a recovered hang, not an error. */
  private static final class NonFatalAnrHint implements NonErrored {}
}
