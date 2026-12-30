package com.ciplnew.bugtracking.profiling;

import com.ciplnew.bugtracking.IContinuousProfiler;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IProfileConverter;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.NoOpContinuousProfiler;
import com.ciplnew.bugtracking.NoOpProfileConverter;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackLevel;
import java.util.Iterator;
import java.util.ServiceLoader;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class ProfilingServiceLoader {

  public static @NotNull IContinuousProfiler loadContinuousProfiler(
      ILogger logger,
      String profilingTracesDirPath,
      int profilingTracesHz,
      IBugTrackExecutorService executorService) {
    try {
      JavaContinuousProfilerProvider provider =
          loadSingleProvider(JavaContinuousProfilerProvider.class);

      if (provider != null) {
        logger.log(
            BugTrackLevel.DEBUG,
            "Loaded continuous profiler from provider: %s",
            provider.getClass().getName());
        return provider.getContinuousProfiler(
            logger, profilingTracesDirPath, profilingTracesHz, executorService);
      }

      logger.log(
          BugTrackLevel.DEBUG, "No continuous profiler provider found, using NoOpContinuousProfiler");
      return NoOpContinuousProfiler.getInstance();
    } catch (Throwable t) {
      logger.log(
          BugTrackLevel.ERROR,
          "Failed to load continuous profiler provider, using NoOpContinuousProfiler",
          t);
      return NoOpContinuousProfiler.getInstance();
    }
  }

  /**
   * Loads a profile converter using ServiceLoader discovery pattern.
   *
   * @return an IProfileConverter instance or null if no provider is found
   */
  public static @NotNull IProfileConverter loadProfileConverter() {
    ILogger logger = ScopesAdapter.getInstance().getGlobalScope().getOptions().getLogger();
    try {
      JavaProfileConverterProvider provider =
          loadSingleProvider(JavaProfileConverterProvider.class);
      if (provider != null) {
        logger.log(
            BugTrackLevel.DEBUG,
            "Loaded profile converter from provider: %s",
            provider.getClass().getName());
        return provider.getProfileConverter();
      } else {
        logger.log(
            BugTrackLevel.DEBUG, "No profile converter provider found, using NoOpProfileConverter");
        return NoOpProfileConverter.getInstance();
      }
    } catch (Throwable t) {
      logger.log(
          BugTrackLevel.ERROR,
          "Failed to load profile converter provider, using NoOpProfileConverter",
          t);
      return NoOpProfileConverter.getInstance();
    }
  }

  // TODO: Verify caching behaviour of ServiceLoader
  private static @Nullable <T> T loadSingleProvider(Class<T> clazz) {
    final ServiceLoader<T> serviceLoader = ServiceLoader.load(clazz);
    final Iterator<T> iterator = serviceLoader.iterator();

    if (iterator.hasNext()) {
      return iterator.next();
    } else {
      return null;
    }
  }
}
