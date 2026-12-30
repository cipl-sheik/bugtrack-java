package com.ciplnew.bugtracking.util;

import com.ciplnew.bugtracking.IContinuousProfiler;
import com.ciplnew.bugtracking.IProfileConverter;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.ManifestVersionDetector;
import com.ciplnew.bugtracking.NoOpContinuousProfiler;
import com.ciplnew.bugtracking.NoOpProfileConverter;
import com.ciplnew.bugtracking.NoopVersionDetector;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.profiling.ProfilingServiceLoader;
import java.io.File;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class InitUtil {
  // temp fix for JDK 21: InitPriority is declared in ascending priority order.
  @SuppressWarnings("EnumOrdinal")
  public static boolean shouldInit(
      final @Nullable BugTrackOptions previousOptions,
      final @NotNull BugTrackOptions newOptions,
      final boolean isEnabled) {
    if (Platform.isJvm() && newOptions.getVersionDetector() instanceof NoopVersionDetector) {
      newOptions.setVersionDetector(new ManifestVersionDetector(newOptions));
    }
    if (newOptions.getVersionDetector().checkForMixedVersions()) {
      newOptions
          .getLogger()
          .log(
              BugTrackLevel.ERROR,
              "Not initializing BugTrack because mixed SDK versions have been detected.");
      final @NotNull String docsUrl =
          Platform.isAndroid()
              ? "https://docs.bugtrack.io/platforms/android/troubleshooting/mixed-versions"
              : "https://docs.bugtrack.io/platforms/java/troubleshooting/mixed-versions";
      throw new IllegalStateException(
          "BugTrack SDK has detected a mix of versions. This is not supported and likely leads to crashes. Please always use the same version of all SDK modules (dependencies). See "
              + docsUrl
              + " for more details.");
    }
    if (!isEnabled) {
      return true;
    }

    if (previousOptions == null) {
      return true;
    }

    if (newOptions.isForceInit()) {
      return true;
    }

    return previousOptions.getInitPriority().ordinal() <= newOptions.getInitPriority().ordinal();
  }

  /**
   * @deprecated reads the executor from the deprecated {@link BugTrackOptions#getExecutorService()};
   *     it will be removed in 9.0.
   */
  @Deprecated
  public static IContinuousProfiler initializeProfiler(@NotNull BugTrackOptions options) {
    // Spring creates the profiler as a bean before BugTrack.init, when no internal services exist
    // yet.
    return initializeProfiler(options, LegacyOptionsBridge.executorOf(options));
  }

  public static IContinuousProfiler initializeProfiler(
      final @NotNull BugTrackOptions options, final @NotNull IBugTrackExecutorService executorService) {
    if (!shouldInitializeProfiler(options)) {
      return options.getContinuousProfiler();
    }

    try {
      String profilingTracesDirPath = getOrCreateProfilingTracesDir(options);
      IContinuousProfiler profiler =
          ProfilingServiceLoader.loadContinuousProfiler(
              options.getLogger(),
              profilingTracesDirPath,
              options.getProfilingTracesHz(),
              executorService);

      if (profiler instanceof NoOpContinuousProfiler) {
        options
            .getLogger()
            .log(
                BugTrackLevel.WARNING,
                "Could not load profiler, profiling will be disabled. If you are using Spring or Spring Boot with the OTEL Agent profiler init will be retried.");
      } else {
        options.setContinuousProfiler(profiler);
        options.getLogger().log(BugTrackLevel.INFO, "Successfully loaded profiler");
      }
    } catch (Exception e) {
      options
          .getLogger()
          .log(BugTrackLevel.ERROR, "Failed to create default profiling traces directory", e);
    }

    return options.getContinuousProfiler();
  }

  public static IProfileConverter initializeProfileConverter(@NotNull BugTrackOptions options) {
    if (!shouldInitializeProfileConverter(options)) {
      return options.getProfilerConverter();
    }

    IProfileConverter converter = ProfilingServiceLoader.loadProfileConverter();

    if (converter instanceof NoOpProfileConverter) {
      options
          .getLogger()
          .log(
              BugTrackLevel.WARNING,
              "Could not load profile converter. If you are using Spring or Spring Boot with the OTEL Agent, profile converter init will be retried.");
    } else {
      options.setProfilerConverter(converter);
      options.getLogger().log(BugTrackLevel.INFO, "Successfully loaded profile converter");
    }

    return options.getProfilerConverter();
  }

  private static boolean shouldInitializeProfiler(@NotNull BugTrackOptions options) {
    return Platform.isJvm()
        && options.isContinuousProfilingEnabled()
        && options.getContinuousProfiler() instanceof NoOpContinuousProfiler;
  }

  private static boolean shouldInitializeProfileConverter(@NotNull BugTrackOptions options) {
    return Platform.isJvm()
        && options.isContinuousProfilingEnabled()
        && options.getProfilerConverter() instanceof NoOpProfileConverter;
  }

  private static String getOrCreateProfilingTracesDir(@NotNull BugTrackOptions options) {
    String profilingTracesDirPath = options.getProfilingTracesDirPath();
    if (profilingTracesDirPath != null) {
      return profilingTracesDirPath;
    }

    File tempDir = new File(System.getProperty("java.io.tmpdir"), "bugtrack_profiling_traces");
    if (!tempDir.mkdirs() && !tempDir.exists()) {
      throw new IllegalArgumentException(
          "Creating a fallback directory for profiling failed in " + tempDir.getAbsolutePath());
    }

    profilingTracesDirPath = tempDir.getAbsolutePath();
    options.setProfilingTracesDirPath(profilingTracesDirPath);
    return profilingTracesDirPath;
  }
}
