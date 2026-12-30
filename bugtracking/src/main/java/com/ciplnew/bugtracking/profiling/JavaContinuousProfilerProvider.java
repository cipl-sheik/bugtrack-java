package com.ciplnew.bugtracking.profiling;

import com.ciplnew.bugtracking.IContinuousProfiler;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * Service provider interface for creating continuous profilers.
 *
 * <p>This interface allows for pluggable continuous profiler implementations that can be discovered
 * at runtime using the ServiceLoader mechanism.
 */
@ApiStatus.Internal
public interface JavaContinuousProfilerProvider {

  /**
   * Creates and returns a continuous profiler instance.
   *
   * @return a continuous profiler instance
   */
  @NotNull
  IContinuousProfiler getContinuousProfiler(
      ILogger logger,
      String profilingTracesDirPath,
      int profilingTracesHz,
      IBugTrackExecutorService executorService);
}
