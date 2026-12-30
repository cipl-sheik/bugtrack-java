package com.ciplnew.bugtracking.asyncprofiler

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.ProfileLifecycle
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.test.MockBugTrackServer
import com.ciplnew.bugtracking.test.initForTest
import com.ciplnew.bugtracking.test.profileChunk
import com.ciplnew.bugtracking.test.transaction
import kotlin.test.AfterTest
import kotlin.test.Test

/** Profiles a transaction with the async profiler and sends both over the real HTTP transport. */
class ContinuousProfilerEndToEndTest {
  private val server = MockBugTrackServer()

  @AfterTest
  fun teardown() {
    BugTrack.close()
    server.close()
  }

  @Test
  fun `a transaction starts a profile whose chunk reaches BugTrack`() {
    initForTest { configure(it) }

    assertProfileChunkReachesBugTrack()
  }

  @Test
  fun `a profile chunk reaches BugTrack after re-init with the same options`() {
    val options = BugTrackOptions().also { configure(it) }
    initForTest(options)
    BugTrack.close()
    initForTest(options)

    assertProfileChunkReachesBugTrack()
  }

  private fun configure(options: BugTrackOptions) {
    options.dsn = server.dsn
    options.tracesSampleRate = 1.0
    options.profileSessionSampleRate = 1.0
    options.profileLifecycle = ProfileLifecycle.TRACE
    // The profiler rejects a traces path with a dot anywhere in it, which the module's absolute
    // path can have.
    options.profilingTracesDirPath =
      "${System.getProperty("java.io.tmpdir")}/bugtracking-profiler-end-to-end-test"
  }

  private fun assertProfileChunkReachesBugTrack() {
    val transaction = BugTrack.startTransaction("transaction name", "op")
    val span = transaction.startChild("child")
    Thread.sleep(100)
    span.finish()
    transaction.finish()

    val sent =
      server.awaitEnvelope { it.transaction()?.transaction == "transaction name" }.transaction()!!
    val profilerId = sent.contexts.profile?.profilerId
    assertThat(profilerId).isNotNull()
    server.awaitEnvelope(timeoutMillis = 30_000) { it.profileChunk()?.profilerId == profilerId }
  }
}
