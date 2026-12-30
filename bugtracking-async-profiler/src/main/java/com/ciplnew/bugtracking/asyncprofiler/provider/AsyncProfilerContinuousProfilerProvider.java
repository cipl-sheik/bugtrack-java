package com.ciplnew.bugtracking.asyncprofiler.provider;

import com.ciplnew.bugtracking.IContinuousProfiler;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.NoOpContinuousProfiler;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.asyncprofiler.profiling.JavaContinuousProfiler;
import com.ciplnew.bugtracking.profiling.JavaContinuousProfilerProvider;
import com.ciplnew.bugtracking.profiling.JavaProfileConverterProvider;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * AsyncProfiler implementation of {@link JavaContinuousProfilerProvider} and {@link
 * JavaProfileConverterProvider}. This provider integrates AsyncProfiler with BugTrack's continuous
 * profiling system and provides profile conversion functionality.
 */
@ApiStatus.Internal
public final class AsyncProfilerContinuousProfilerProvider
    implements JavaContinuousProfilerProvider {

  @Override
  public @NotNull IContinuousProfiler getContinuousProfiler(
      ILogger logger,
      String profilingTracesDirPath,
      int profilingTracesHz,
      IBugTrackExecutorService executorService) {
    try {
      return new JavaContinuousProfiler(
          logger, profilingTracesDirPath, profilingTracesHz, executorService);
    } catch (Exception e) {
      logger.log(
          BugTrackLevel.WARNING,
          "Failed to initialize AsyncProfiler. Profiling will be disabled.",
          e);
      return NoOpContinuousProfiler.getInstance();
    }
  }
}
