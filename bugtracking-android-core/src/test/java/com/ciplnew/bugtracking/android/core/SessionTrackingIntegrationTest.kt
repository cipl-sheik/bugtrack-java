package com.ciplnew.bugtracking.android.core

import android.content.Context
import androidx.lifecycle.Lifecycle.Event.ON_START
import androidx.lifecycle.Lifecycle.Event.ON_STOP
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ciplnew.bugtracking.CheckIn
import com.ciplnew.bugtracking.Hint
import com.ciplnew.bugtracking.IScope
import com.ciplnew.bugtracking.IBugTrackClient
import com.ciplnew.bugtracking.ProfileChunk
import com.ciplnew.bugtracking.ProfilingTraceData
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackLogEvent
import com.ciplnew.bugtracking.BugTrackLogEvents
import com.ciplnew.bugtracking.BugTrackMetricsEvent
import com.ciplnew.bugtracking.BugTrackMetricsEvents
import com.ciplnew.bugtracking.BugTrackReplayEvent
import com.ciplnew.bugtracking.Session
import com.ciplnew.bugtracking.TraceContext
import com.ciplnew.bugtracking.UserFeedback
import com.ciplnew.bugtracking.protocol.Feedback
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import com.ciplnew.bugtracking.transport.RateLimiter
import java.util.LinkedList
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class SessionTrackingIntegrationTest {
  private lateinit var context: Context

  @BeforeTest
  fun `set up`() {
    AppState.getInstance().resetInstance()
    context = ApplicationProvider.getApplicationContext()
  }

  @Test
  fun `session tracking works properly with multiple backgrounds and foregrounds`() {
    lateinit var options: BugTrackAndroidOptions
    initForTest(context) {
      it.dsn = "https://key@bugtracking.io/proj"
      it.release = "com.ciplnew.bugtracking.samples@2.3.0"
      it.environment = "production"
      it.sessionTrackingIntervalMillis = 0L
      options = it
    }
    val client = CapturingBugTrackClient()
    BugTrack.bindClient(client)
    val lifecycle = setupLifecycle()
    val initSid = lastSessionId()

    lifecycle.handleLifecycleEvent(ON_START)
    val sidAfterFirstStart = lastSessionId()
    Thread.sleep(100L)
    lifecycle.handleLifecycleEvent(ON_STOP)
    Thread.sleep(100L)
    val sidAfterFirstStop = lastSessionId()

    Thread.sleep(100L)

    lifecycle.handleLifecycleEvent(ON_START)
    val sidAfterSecondStart = lastSessionId()
    Thread.sleep(100L)
    lifecycle.handleLifecycleEvent(ON_STOP)
    Thread.sleep(100L)
    val sidAfterSecondStop = lastSessionId()
    // we bind our CapturingBugTrackClient only after .init is called, so we'll be able to capture
    // only the Exited status of the session started in .init
    val initSessionUpdate = client.sessionUpdates.pop()
    assertTrue {
      initSid == initSessionUpdate.sessionId.toString() &&
        Session.State.Exited == initSessionUpdate.status
    }

    val afterFirstStartSessionUpdate = client.sessionUpdates.pop()
    assertTrue {
      sidAfterFirstStart == afterFirstStartSessionUpdate.sessionId.toString() &&
        Session.State.Ok == afterFirstStartSessionUpdate.status
    }

    val afterFirstStopSessionUpdate = client.sessionUpdates.pop()
    assertTrue {
      "null" == sidAfterFirstStop &&
        sidAfterFirstStart == afterFirstStopSessionUpdate.sessionId.toString() &&
        Session.State.Exited == afterFirstStopSessionUpdate.status
    }

    val afterSecondStartSessionUpdate = client.sessionUpdates.pop()
    assertTrue {
      sidAfterSecondStart == afterSecondStartSessionUpdate.sessionId.toString() &&
        Session.State.Ok == afterSecondStartSessionUpdate.status
    }

    val afterSecondStopSessionUpdate = client.sessionUpdates.pop()
    assertTrue {
      "null" == sidAfterSecondStop &&
        sidAfterSecondStart == afterSecondStopSessionUpdate.sessionId.toString() &&
        Session.State.Exited == afterSecondStopSessionUpdate.status
    }
  }

  private fun lastSessionId(): String? {
    var sid: String? = null
    BugTrack.configureScope { scope -> sid = scope.session?.sessionId.toString() }
    return sid
  }

  private fun setupLifecycle(): LifecycleRegistry {
    val lifecycle = LifecycleRegistry(ProcessLifecycleOwner.get())
    lifecycle.addObserver(AppState.getInstance().lifecycleObserver!!)
    return lifecycle
  }

  private class CapturingBugTrackClient : IBugTrackClient {
    val sessionUpdates = LinkedList<Session>()

    override fun isEnabled(): Boolean = true

    override fun captureEvent(event: BugTrackEvent, scope: IScope?, hint: Hint?): BugTrackId {
      TODO("Not yet implemented")
    }

    override fun close(isRestarting: Boolean) {
      TODO("Not yet implemented")
    }

    override fun close() {
      TODO("Not yet implemented")
    }

    override fun flush(timeoutMillis: Long) {
      TODO("Not yet implemented")
    }

    override fun captureFeedback(feedback: Feedback, hint: Hint?, scope: IScope): BugTrackId {
      TODO("Not yet implemented")
    }

    override fun captureReplayEvent(
      event: BugTrackReplayEvent,
      scope: IScope?,
      hint: Hint?,
    ): BugTrackId {
      TODO("Not yet implemented")
    }

    override fun captureUserFeedback(userFeedback: UserFeedback) {
      TODO("Not yet implemented")
    }

    override fun captureSession(session: Session, hint: Hint?) {
      sessionUpdates.add(session)
    }

    override fun captureEnvelope(envelope: BugTrackEnvelope, hint: Hint?): BugTrackId? {
      TODO("Not yet implemented")
    }

    override fun captureTransaction(
      transaction: BugTrackTransaction,
      traceContext: TraceContext?,
      scope: IScope?,
      hint: Hint?,
      profilingTraceData: ProfilingTraceData?,
    ): BugTrackId {
      TODO("Not yet implemented")
    }

    override fun captureProfileChunk(profileChunk: ProfileChunk, scope: IScope?): BugTrackId {
      TODO("Not yet implemented")
    }

    override fun captureCheckIn(checkIn: CheckIn, scope: IScope?, hint: Hint?): BugTrackId {
      TODO("Not yet implemented")
    }

    override fun captureLog(event: BugTrackLogEvent, scope: IScope?) {
      TODO("Not yet implemented")
    }

    override fun captureBatchedLogEvents(logEvents: BugTrackLogEvents) {
      TODO("Not yet implemented")
    }

    override fun captureMetric(event: BugTrackMetricsEvent, scope: IScope?, hint: Hint?) {
      TODO("Not yet implemented")
    }

    override fun captureBatchedMetricsEvents(metricsEvents: BugTrackMetricsEvents) {
      TODO("Not yet implemented")
    }

    override fun getRateLimiter(): RateLimiter? {
      TODO("Not yet implemented")
    }
  }
}
