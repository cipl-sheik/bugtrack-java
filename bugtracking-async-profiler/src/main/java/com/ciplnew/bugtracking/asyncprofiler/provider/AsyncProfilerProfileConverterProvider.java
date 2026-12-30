package com.ciplnew.bugtracking.asyncprofiler.provider;

import com.ciplnew.bugtracking.IProfileConverter;
import com.ciplnew.bugtracking.asyncprofiler.convert.JfrAsyncProfilerToBugTrackProfileConverter;
import com.ciplnew.bugtracking.profiling.JavaProfileConverterProvider;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * AsyncProfiler implementation of {@link JavaProfileConverterProvider}. This provider integrates
 * AsyncProfiler's JFR converter with BugTrack's profiling system.
 */
@ApiStatus.Internal
public final class AsyncProfilerProfileConverterProvider implements JavaProfileConverterProvider {

  @Override
  public @NotNull IProfileConverter getProfileConverter() {
    return new AsyncProfilerProfileConverter();
  }

  /**
   * Internal implementation of IProfileConverter that delegates to
   * JfrAsyncProfilerToBugTrackProfileConverter.
   */
  public static final class AsyncProfilerProfileConverter implements IProfileConverter {

    @Override
    public @NotNull com.ciplnew.bugtracking.protocol.profiling.BugTrackProfile convertFromFile(
        @NotNull String jfrFilePath) throws java.io.IOException {
      return JfrAsyncProfilerToBugTrackProfileConverter.convertFromFileStatic(jfrFilePath);
    }
  }
}
