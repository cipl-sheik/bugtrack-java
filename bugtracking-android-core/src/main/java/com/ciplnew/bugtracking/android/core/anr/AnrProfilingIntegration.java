package com.ciplnew.bugtracking.android.core.anr;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.android.core.AppState;
import com.ciplnew.bugtracking.android.core.BugTrackAndroidOptions;
import com.ciplnew.bugtracking.android.core.hang.HangManager;
import com.ciplnew.bugtracking.android.core.hang.HangRecord;
import com.ciplnew.bugtracking.android.core.hang.HangRecordingListener;
import com.ciplnew.bugtracking.android.core.hang.HangRecordingRequest;
import com.ciplnew.bugtracking.util.Objects;
import com.ciplnew.bugtracking.util.BugTrackRandom;
import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Captures main-thread stack profiles while the app is unresponsive and attaches them to ANR events
 * on the next app start.
 *
 * <p>Subscribes to the {@link HangManager} of the options for the SDK lifetime, and draws the
 * sample rate at each hang. The hang manager writes the stacks of a sampled hang to disk. An
 * unsampled hang needs nothing from the hang manager.
 *
 * <p>Enable via {@link BugTrackAndroidOptions#setAnrProfilingSampleRate(Double)} or the {@code
 * com.ciplnew.bugtracking.anr.profiling.sample-rate} manifest metadata.
 */
public final class AnrProfilingIntegration
    implements Integration, Closeable, AppState.AppStateListener, Runnable {

  // StackTraceConverter expects the samples this far apart.
  public static final long POLLING_INTERVAL_MS = HangManager.DEFAULT_POLLING_INTERVAL_MS;
  public static final long THRESHOLD_ANR_MS = 4000;

  private final @NotNull AtomicReference<HangManager> subscribedManager = new AtomicReference<>();
  private final @NotNull AtomicReference<HangRecordingListener> subscription =
      new AtomicReference<>();

  @Override
  public void register(final @NotNull IScopes scopes, final @NotNull BugTrackOptions options) {
    final @NotNull BugTrackAndroidOptions androidOptions =
        Objects.requireNonNull(
            (options instanceof BugTrackAndroidOptions) ? (BugTrackAndroidOptions) options : null,
            "BugTrackAndroidOptions is required");
    if (!androidOptions.isAnrProfilingEnabled()) {
      return;
    }
    final @NotNull ILogger logger = options.getLogger();
    if (androidOptions.getCacheDirPath() == null) {
      logger.log(BugTrackLevel.WARNING, "ANR Profiling is enabled but cacheDirPath is not set");
      return;
    }
    final @Nullable HangManager manager = androidOptions.getHangManager();
    if (manager == null) {
      logger.log(BugTrackLevel.WARNING, "ANR Profiling is enabled but there is no hang manager");
      return;
    }
    if (!subscribedManager.compareAndSet(null, manager)) {
      return;
    }
    final @NotNull HangRecordingListener listener = new ProfileSampler(androidOptions);
    subscription.set(listener);
    manager.subscribe(listener);
    addIntegrationToSdkVersion("AnrProfiling");
  }

  @Override
  public void close() throws IOException {
    final @Nullable HangManager manager = subscribedManager.getAndSet(null);
    final @Nullable HangRecordingListener listener = subscription.getAndSet(null);
    if (manager != null && listener != null) {
      manager.unsubscribe(listener);
    }
  }

  /**
   * @deprecated Not used by the SDK any more.
   */
  @Deprecated
  @Override
  public void onForeground() {}

  /**
   * @deprecated Not used by the SDK any more.
   */
  @Deprecated
  @Override
  public void onBackground() {}

  /**
   * @deprecated Not used by the SDK any more.
   */
  @Deprecated
  @Override
  public void run() {}

  private static final class ProfileSampler implements HangRecordingListener {

    private final @NotNull BugTrackAndroidOptions options;

    ProfileSampler(final @NotNull BugTrackAndroidOptions options) {
      this.options = options;
    }

    @Override
    public @Nullable HangRecordingRequest onHangStarted() {
      final @Nullable Double sampleRate = options.getAnrProfilingSampleRate();
      if (sampleRate != null && BugTrackRandom.current().nextDouble() < sampleRate) {
        return new HangRecordingRequest(true, true);
      }
      return null;
    }

    @Override
    public void onHangRecorded(final @NotNull HangRecord record) {
      // The fatal path reads the profile from disk at the next launch, it needs no record.
    }
  }
}
