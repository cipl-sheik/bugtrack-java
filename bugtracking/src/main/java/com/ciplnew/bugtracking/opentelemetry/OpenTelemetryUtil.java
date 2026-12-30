package com.ciplnew.bugtracking.opentelemetry;

import com.ciplnew.bugtracking.NoOpLogger;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOpenTelemetryMode;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.util.LoadClass;
import com.ciplnew.bugtracking.util.Platform;
import com.ciplnew.bugtracking.util.SpanUtils;
import java.util.Collections;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class OpenTelemetryUtil {

  @ApiStatus.Internal
  public static void applyIgnoredSpanOrigins(final @NotNull BugTrackOptions options) {
    if (Platform.isJvm()) {
      final @NotNull List<String> ignored = ignoredSpanOrigins(options);
      for (String origin : ignored) {
        options.addIgnoredSpanOrigin(origin);
      }
    }
  }

  @ApiStatus.Internal
  public static void updateOpenTelemetryModeIfAuto(
      final @NotNull BugTrackOptions options, final @NotNull LoadClass loadClass) {
    if (!Platform.isJvm()) {
      return;
    }

    final @NotNull BugTrackOpenTelemetryMode openTelemetryMode = options.getOpenTelemetryMode();
    if (BugTrackOpenTelemetryMode.AUTO.equals(openTelemetryMode)) {
      if (loadClass.isClassAvailable(
          "com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker", NoOpLogger.getInstance())) {
        options
            .getLogger()
            .log(BugTrackLevel.DEBUG, "openTelemetryMode has been inferred from AUTO to AGENT");
        options.setOpenTelemetryMode(BugTrackOpenTelemetryMode.AGENT);
        return;
      }
      if (loadClass.isClassAvailable(
          "com.ciplnew.bugtracking.opentelemetry.agent.AgentlessMarker", NoOpLogger.getInstance())) {
        options
            .getLogger()
            .log(BugTrackLevel.DEBUG, "openTelemetryMode has been inferred from AUTO to AGENTLESS");
        options.setOpenTelemetryMode(BugTrackOpenTelemetryMode.AGENTLESS);
        return;
      }
      if (loadClass.isClassAvailable(
          "com.ciplnew.bugtracking.opentelemetry.agent.AgentlessSpringMarker", NoOpLogger.getInstance())) {
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG,
                "openTelemetryMode has been inferred from AUTO to AGENTLESS_SPRING");
        options.setOpenTelemetryMode(BugTrackOpenTelemetryMode.AGENTLESS_SPRING);
        return;
      }
    }
  }

  private static @NotNull List<String> ignoredSpanOrigins(final @NotNull BugTrackOptions options) {
    final @NotNull BugTrackOpenTelemetryMode openTelemetryMode = options.getOpenTelemetryMode();

    if (BugTrackOpenTelemetryMode.OFF.equals(openTelemetryMode)) {
      return Collections.emptyList();
    }

    return SpanUtils.ignoredSpanOriginsForOpenTelemetry(openTelemetryMode);
  }
}
