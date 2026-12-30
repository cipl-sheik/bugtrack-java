package com.ciplnew.bugtracking.profiling

import com.ciplnew.bugtracking.IContinuousProfiler
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.IProfileConverter
import com.ciplnew.bugtracking.IBugTrackExecutorService
import com.ciplnew.bugtracking.ProfileLifecycle
import com.ciplnew.bugtracking.BugTrackDate
import com.ciplnew.bugtracking.TracesSampler
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.protocol.profiling.BugTrackProfile
import kotlin.test.Test
import org.mockito.kotlin.mock

class ProfilingServiceLoaderTest {
  @Test
  fun loadsProfileConverterStub() {
    val service = ProfilingServiceLoader.loadProfileConverter()
    assert(service is ProfileConverterStub)
  }

  @Test
  fun loadsProfilerStub() {
    val logger = mock<ILogger>()

    val service = ProfilingServiceLoader.loadContinuousProfiler(logger, "", 10, null)
    assert(service is ContinuousProfilerStub)
  }
}

class JavaProfileConverterProviderStub : JavaProfileConverterProvider {
  override fun getProfileConverter(): IProfileConverter {
    return ProfileConverterStub()
  }
}

class ProfileConverterStub() : IProfileConverter {
  override fun convertFromFile(jfrFilePath: String): BugTrackProfile {
    TODO("Not yet implemented")
  }
}

class JavaProfilerProviderStub : JavaContinuousProfilerProvider {
  override fun getContinuousProfiler(
    logger: ILogger?,
    profilingTracesDirPath: String?,
    profilingTracesHz: Int,
    executorService: IBugTrackExecutorService?,
  ): IContinuousProfiler {
    return ContinuousProfilerStub()
  }
}

class ContinuousProfilerStub() : IContinuousProfiler {
  override fun isRunning(): Boolean {
    TODO("Not yet implemented")
  }

  override fun startProfiler(profileLifecycle: ProfileLifecycle, tracesSampler: TracesSampler) {
    TODO("Not yet implemented")
  }

  override fun stopProfiler(profileLifecycle: ProfileLifecycle) {
    TODO("Not yet implemented")
  }

  override fun close(isTerminating: Boolean) = Unit

  override fun reevaluateSampling() {
    TODO("Not yet implemented")
  }

  override fun getProfilerId(): BugTrackId {
    TODO("Not yet implemented")
  }

  override fun getChunkId(): BugTrackId {
    TODO("Not yet implemented")
  }

  override fun getProfileRecordingState(
    profilerId: BugTrackId,
    startTime: BugTrackDate,
    endTime: BugTrackDate,
  ): ProfileRecordingState {
    TODO("Not yet implemented")
  }
}
