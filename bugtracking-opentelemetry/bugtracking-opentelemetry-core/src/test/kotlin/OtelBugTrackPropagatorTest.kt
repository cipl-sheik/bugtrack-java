package com.ciplnew.bugtracking.opentelemetry

import io.opentelemetry.api.common.Attributes
import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.SpanContext
import io.opentelemetry.api.trace.TraceFlags
import io.opentelemetry.api.trace.TraceState
import io.opentelemetry.context.Context
import io.opentelemetry.context.propagation.TextMapGetter
import io.opentelemetry.context.propagation.TextMapSetter
import io.opentelemetry.semconv.UrlAttributes
import com.ciplnew.bugtracking.BaggageHeader
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackTraceHeader
import com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_BAGGAGE_KEY
import com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_SCOPES_KEY
import com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_TRACE_KEY
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class OtelBugTrackPropagatorTest {
  val spanStorage: BugTrackWeakSpanStorage = BugTrackWeakSpanStorage.getInstance()

  @BeforeTest
  fun setup() {
    BugTrack.init("https://key@bugtracking.io/proj")
  }

  @AfterTest
  fun cleanup() {
    spanStorage.clear()
    BugTrack.close()
    Context.root().makeCurrent()
  }

  @Test
  fun `propagator registers for bugtracking-trace and baggage`() {
    val propagator = OtelBugTrackPropagator()
    assertEquals(listOf("bugtracking-trace", "baggage"), propagator.fields())
  }

  @Test
  fun `invalid bugtracking trace header returns context without modification`() {
    val propagator = OtelBugTrackPropagator()
    val carrier: Map<String, String> =
      mapOf(
        "bugtracking-trace" to "wrong",
        "baggage" to
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      )
    val scopeInContext = BugTrack.forkedRootScopes("test")

    val newContext =
      propagator.extract(
        Context.root().with(BUGTRACK_SCOPES_KEY, scopeInContext),
        carrier,
        MapGetter(),
      )

    val scopes = newContext.get(BUGTRACK_SCOPES_KEY)
    assertNotNull(scopes)
    assertSame(scopeInContext, scopes)
  }

  @Test
  fun `ignores incoming headers when strict continuation rejects org id`() {
    BugTrack.init { options ->
      options.dsn = "https://key@o2.ingest.bugtracking.io/123"
      options.isStrictTraceContinuation = true
    }
    val propagator = OtelBugTrackPropagator()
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

  @Test
  fun `uses incoming headers`() {
    val propagator = OtelBugTrackPropagator()
    val carrier: Map<String, String> =
      mapOf(
        "bugtracking-trace" to "f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1",
        "baggage" to
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      )
    val newContext = propagator.extract(Context.root(), carrier, MapGetter())

    val span = Span.fromContext(newContext)
    assertEquals("f9118105af4a2d42b4124532cd1065ff", span.spanContext.traceId)
    assertEquals("424cffc8f94feeee", span.spanContext.spanId)
    assertTrue(span.spanContext.isSampled)

    assertEquals(
      "f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1",
      newContext.get(BUGTRACK_TRACE_KEY)?.value,
    )
    assertEquals(
      "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      newContext.get(BUGTRACK_BAGGAGE_KEY)?.toHeaderString(null),
    )
  }

  @Test
  fun `injects headers if no URL`() {
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    val bugtrackingSpan = mock<IOtelSpanWrapper>()
    whenever(bugtrackingSpan.toBugTrackTrace())
      .thenReturn(BugTrackTraceHeader("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1"))
    whenever(bugtrackingSpan.toBaggageHeader(anyOrNull()))
      .thenReturn(
        BaggageHeader(
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
        ),
      )
    val otelSpanContext =
      SpanContext.create(
        "f9118105af4a2d42b4124532cd1065ff",
        "424cffc8f94feeee",
        TraceFlags.getSampled(),
        TraceState.getDefault(),
      )
    val otelSpan = Span.wrap(otelSpanContext)
    spanStorage.storeBugTrackSpan(otelSpanContext, bugtrackingSpan)

    propagator.inject(Context.root().with(otelSpan), carrier, MapSetter())

    assertEquals("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1", carrier["bugtracking-trace"])
    assertEquals(
      "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      carrier["baggage"],
    )
  }

  @Test
  fun `injects headers if URL in span attributes with default options`() {
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    val otelAttributes = Attributes.of(UrlAttributes.URL_FULL, "https://bugtracking.io/some/path")
    val bugtrackingSpan = mock<IOtelSpanWrapper>()
    whenever(bugtrackingSpan.toBugTrackTrace())
      .thenReturn(BugTrackTraceHeader("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1"))
    whenever(bugtrackingSpan.toBaggageHeader(anyOrNull()))
      .thenReturn(
        BaggageHeader(
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
        ),
      )
    whenever(bugtrackingSpan.openTelemetrySpanAttributes).thenReturn(otelAttributes)
    val otelSpanContext =
      SpanContext.create(
        "f9118105af4a2d42b4124532cd1065ff",
        "424cffc8f94feeee",
        TraceFlags.getSampled(),
        TraceState.getDefault(),
      )
    val otelSpan = Span.wrap(otelSpanContext)
    spanStorage.storeBugTrackSpan(otelSpanContext, bugtrackingSpan)

    propagator.inject(Context.root().with(otelSpan), carrier, MapSetter())

    assertEquals("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1", carrier["bugtracking-trace"])
    assertEquals(
      "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      carrier["baggage"],
    )
  }

  @Test
  fun `injects headers if URL in span attributes with tracePropagationTargets set to same url`() {
    BugTrack.init { options ->
      options.dsn = "https://key@bugtracking.io/proj"
      options.setTracePropagationTargets(listOf("bugtracking.io"))
    }
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    val otelAttributes = Attributes.of(UrlAttributes.URL_FULL, "https://bugtracking.io/some/path")
    val bugtrackingSpan = mock<IOtelSpanWrapper>()
    whenever(bugtrackingSpan.toBugTrackTrace())
      .thenReturn(BugTrackTraceHeader("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1"))
    whenever(bugtrackingSpan.toBaggageHeader(anyOrNull()))
      .thenReturn(
        BaggageHeader(
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
        ),
      )
    whenever(bugtrackingSpan.openTelemetrySpanAttributes).thenReturn(otelAttributes)
    val otelSpanContext =
      SpanContext.create(
        "f9118105af4a2d42b4124532cd1065ff",
        "424cffc8f94feeee",
        TraceFlags.getSampled(),
        TraceState.getDefault(),
      )
    val otelSpan = Span.wrap(otelSpanContext)
    spanStorage.storeBugTrackSpan(otelSpanContext, bugtrackingSpan)

    propagator.inject(Context.root().with(otelSpan), carrier, MapSetter())

    assertEquals("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1", carrier["bugtracking-trace"])
    assertEquals(
      "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      carrier["baggage"],
    )
  }

  @Test
  fun `does not inject headers if URL in span attributes with tracePropagationTargets set to different url`() {
    BugTrack.init { options ->
      options.dsn = "https://key@bugtracking.io/proj"
      options.setTracePropagationTargets(listOf("github.com"))
    }
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    val otelAttributes = Attributes.of(UrlAttributes.URL_FULL, "https://bugtracking.io/some/path")
    val bugtrackingSpan = mock<IOtelSpanWrapper>()
    whenever(bugtrackingSpan.toBugTrackTrace())
      .thenReturn(BugTrackTraceHeader("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1"))
    whenever(bugtrackingSpan.toBaggageHeader(anyOrNull()))
      .thenReturn(
        BaggageHeader(
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
        ),
      )
    whenever(bugtrackingSpan.openTelemetrySpanAttributes).thenReturn(otelAttributes)
    val otelSpanContext =
      SpanContext.create(
        "f9118105af4a2d42b4124532cd1065ff",
        "424cffc8f94feeee",
        TraceFlags.getSampled(),
        TraceState.getDefault(),
      )
    val otelSpan = Span.wrap(otelSpanContext)
    spanStorage.storeBugTrackSpan(otelSpanContext, bugtrackingSpan)

    propagator.inject(Context.root().with(otelSpan), carrier, MapSetter())

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `does not inject headers if URL in span attributes with tracePropagationTargets set to same url but trace sampling disabled`() {
    BugTrack.init { options ->
      options.dsn = "https://key@bugtracking.io/proj"
      options.setTracePropagationTargets(listOf("bugtracking.io"))
      options.isTraceSampling = false
    }
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    val otelAttributes = Attributes.of(UrlAttributes.URL_FULL, "https://bugtracking.io/some/path")
    val bugtrackingSpan = mock<IOtelSpanWrapper>()
    whenever(bugtrackingSpan.toBugTrackTrace())
      .thenReturn(BugTrackTraceHeader("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1"))
    whenever(bugtrackingSpan.toBaggageHeader(anyOrNull()))
      .thenReturn(
        BaggageHeader(
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
        ),
      )
    whenever(bugtrackingSpan.openTelemetrySpanAttributes).thenReturn(otelAttributes)
    val otelSpanContext =
      SpanContext.create(
        "f9118105af4a2d42b4124532cd1065ff",
        "424cffc8f94feeee",
        TraceFlags.getSampled(),
        TraceState.getDefault(),
      )
    val otelSpan = Span.wrap(otelSpanContext)
    spanStorage.storeBugTrackSpan(otelSpanContext, bugtrackingSpan)

    propagator.inject(Context.root().with(otelSpan), carrier, MapSetter())

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `does not inject headers if bugtracking span missing`() {
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    val otelSpanContext =
      SpanContext.create(
        "f9118105af4a2d42b4124532cd1065ff",
        "424cffc8f94feeee",
        TraceFlags.getSampled(),
        TraceState.getDefault(),
      )
    val otelSpan = Span.wrap(otelSpanContext)

    propagator.inject(Context.root().with(otelSpan), carrier, MapSetter())

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `does not inject headers if bugtracking span noop`() {
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    val bugtrackingSpan = mock<IOtelSpanWrapper>()
    whenever(bugtrackingSpan.isNoOp).thenReturn(true)
    val otelSpanContext =
      SpanContext.create(
        "f9118105af4a2d42b4124532cd1065ff",
        "424cffc8f94feeee",
        TraceFlags.getSampled(),
        TraceState.getDefault(),
      )
    val otelSpan = Span.wrap(otelSpanContext)
    spanStorage.storeBugTrackSpan(otelSpanContext, bugtrackingSpan)

    propagator.inject(Context.root().with(otelSpan), carrier, MapSetter())

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `does not inject headers if span is missing`() {
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    propagator.inject(Context.root(), carrier, MapSetter())

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `does not inject headers if span is invalid`() {
    val propagator = OtelBugTrackPropagator()
    val carrier = mutableMapOf<String, String>()

    propagator.inject(Context.root().with(Span.getInvalid()), carrier, MapSetter())

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }
}

class MapGetter : TextMapGetter<Map<String, String>> {
  override fun keys(carrier: Map<String, String>): MutableIterable<String> =
    carrier.keys.toMutableList()

  override fun get(carrier: Map<String, String>?, key: String): String? = carrier?.get(key)
}

class MapSetter : TextMapSetter<MutableMap<String, String>> {
  override fun set(carrier: MutableMap<String, String>?, key: String, value: String) {
    carrier?.set(key, value)
  }
}
