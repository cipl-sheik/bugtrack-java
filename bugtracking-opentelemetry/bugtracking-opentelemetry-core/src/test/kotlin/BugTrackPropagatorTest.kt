package com.ciplnew.bugtracking.opentelemetry

import io.opentelemetry.api.trace.Span
import io.opentelemetry.context.Context
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_BAGGAGE_KEY
import com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_TRACE_KEY
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull

class BugTrackPropagatorTest {

  @BeforeTest
  fun setup() {
    BugTrack.init("https://key@bugtracking.io/proj")
  }

  @AfterTest
  fun teardown() {
    BugTrack.close()
    Context.root().makeCurrent()
  }

  @Suppress("DEPRECATION")
  @Test
  fun `ignores incoming headers when strict continuation rejects org id`() {
    BugTrack.init { options ->
      options.dsn = "https://key@o2.ingest.bugtracking.io/123"
      options.isStrictTraceContinuation = true
    }

    val propagator = BugTrackPropagator()
    val carrier: Map<String, String> =
      mapOf(
        "bugtracking-trace" to "f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1",
        "baggage" to "bugtracking-trace_id=f9118105af4a2d42b4124532cd1065ff,bugtracking-org_id=1",
      )

    val newContext = propagator.extract(Context.root(), carrier, MapGetter())

    assertFalse(Span.fromContext(newContext).spanContext.isValid)
    assertNull(newContext.get(BUGTRACK_TRACE_KEY))
    assertNull(newContext.get(BUGTRACK_BAGGAGE_KEY))
  }
}
