package com.ciplnew.bugtracking.samples.android;

import android.app.Application;
import android.os.StrictMode;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.samples.android.sqlite.SampleDatabases;

/** Apps. main Application. */
public class MyApplication extends Application {

  @Override
  public void onCreate() {
    // Make Session Replay fail fast instead of silently degrading masking when an exception is
    // swallowed (e.g. unsupported/obfuscated Compose internals). This way regressions surface as
    // crashes in our release/obfuscated builds that run on real devices in CI. Only meant for our
    // own sample/UI-test apps, customers should never set this.
    System.setProperty("com.ciplnew.bugtracking.replay.compose.fail-fast", "true");
    BugTrack.startProfiler();
    strictMode();
    super.onCreate();

    extendAppStartExample();

    SampleDatabases.INSTANCE.warmUp(this);

    // Example how to initialize the SDK manually which allows access to BugTrackOptions callbacks.
    // Make sure you disable the auto init via manifest meta-data: com.ciplnew.bugtracking.auto-init=false
    // BugTrackAndroid.init(
    //    this,
    //    options -> {
    //      /*
    //      use options, for example, to add a beforeSend callback:
    //
    //      options.setBeforeSend((event, hint) -> {
    //        process event
    //      });
    //       */
    //    });
  }

  // Example of extending the app start: launch-time work done here (after the SDK auto-inits) is
  // included in the app start measurement. Requires standalone app start tracing
  // (com.ciplnew.bugtracking.standalone-app-start-tracing.enable in the manifest). The artificial delays stand in
  // for real launch work, e.g. loading remote config or feature flags before the first screen.
  private void extendAppStartExample() {
    BugTrack.extendAppStart();

    final ISpan extendedSpan = BugTrack.getExtendedAppStartSpan();
    if (extendedSpan != null) {
      final ISpan configSpan = extendedSpan.startChild("remote_config", "Load remote config");
      artificialDelay(200);
      configSpan.finish();

      final ISpan flagsSpan = extendedSpan.startChild("feature_flags", "Fetch feature flags");
      artificialDelay(100);
      flagsSpan.finish();
    }

    BugTrack.finishExtendedAppStart();
  }

  private static void artificialDelay(final long millis) {
    try {
      Thread.sleep(millis);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private void strictMode() {
    //    https://developer.android.com/reference/android/os/StrictMode
    //    StrictMode is a developer tool which detects things you might be doing by accident and
    //    brings them to your attention so you can fix them.
    if (BuildConfig.DEBUG) {
      StrictMode.setThreadPolicy(
          new StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build());

      StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build());
    }
  }
}
