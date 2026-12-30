package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.IBugTrackClient;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.metrics.MetricsBatchProcessor;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class AndroidMetricsBatchProcessor extends MetricsBatchProcessor
    implements AppState.AppStateListener {

  public AndroidMetricsBatchProcessor(
      final @NotNull BugTrackOptions options, final @NotNull IBugTrackClient client) {
    super(options, client);
    AppState.getInstance().addAppStateListener(this);
  }

  @Override
  public void onForeground() {
    // no-op
  }

  @Override
  @SuppressWarnings("FutureReturnValueIgnored")
  public void onBackground() {
    if (!hasAcceptedItem) {
      return;
    }
    try {
      // Created through the public batch processor factory, which only passes the options.
      LegacyOptionsBridge.executorOf(options)
          .submit(
              new Runnable() {
                @Override
                public void run() {
                  flush(MetricsBatchProcessor.FLUSH_AFTER_MS);
                }
              });
    } catch (Throwable t) {
      options
          .getLogger()
          .log(BugTrackLevel.ERROR, t, "Failed to submit metrics flush in onBackground()");
    }
  }

  @Override
  public void close(boolean isRestarting) {
    AppState.getInstance().removeAppStateListener(this);
    super.close(isRestarting);
  }
}
