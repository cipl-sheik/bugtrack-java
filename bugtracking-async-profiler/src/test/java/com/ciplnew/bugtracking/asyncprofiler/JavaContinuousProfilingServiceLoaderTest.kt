package com.ciplnew.bugtracking.asyncprofiler

import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.asyncprofiler.profiling.JavaContinuousProfiler
import com.ciplnew.bugtracking.asyncprofiler.provider.AsyncProfilerProfileConverterProvider
import com.ciplnew.bugtracking.profiling.ProfilingServiceLoader
import kotlin.test.Test
import org.mockito.kotlin.mock

class JavaContinuousProfilingServiceLoaderTest {
  @Test
  fun loadsAsyncProfilerProfileConverter() {
    val service = ProfilingServiceLoader.loadProfileConverter()
    assert(service is AsyncProfilerProfileConverterProvider.AsyncProfilerProfileConverter)
  }

  @Test
  fun loadsJavaAsyncProfiler() {
    val logger = mock<ILogger>()

    val service = ProfilingServiceLoader.loadContinuousProfiler(logger, "", 10, null)
    assert(service is JavaContinuousProfiler)
  }
}
