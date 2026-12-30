package com.ciplnew.bugtracking.opentelemetry.otlp

import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.SpanContext
import io.opentelemetry.api.trace.TraceFlags
import io.opentelemetry.api.trace.TraceState
import io.opentelemetry.context.Context
import io.opentelemetry.context.propagation.TextMapGetter
import io.opentelemetry.context.propagation.TextMapSetter
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import io.opentelemetry.sdk.trace.export.SpanExporter
import com.ciplnew.bugtracking.Baggage
import com.ciplnew.bugtracking.BugTrack
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpenTelemetryOtlpPropagatorTest {

  @BeforeTest
  fun setup() {
    BugTrack.init("https://key@bugtracking.io/proj")
  }

  @AfterTest
  fun teardown() {
    BugTrack.close()
    Context.root().makeCurrent()
  }

  @Test
  fun `propagator registers for bugtracking-trace and baggage`() {
    val propagator = OpenTelemetryOtlpPropagator()
    assertEquals(listOf("bugtracking-trace", "baggage"), propagator.fields())
  }

  @Test
  fun `invalid bugtracking trace header returns context without modification`() {
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier: Map<String, String> =
      mapOf(
        "bugtracking-trace" to "wrong",
        "baggage" to
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      )
    val scopeInContext = BugTrack.forkedRootScopes("test")

    val newContext = propagator.extract(Context.root(), carrier, MapGetter())

    val baggage = newContext.get(OpenTelemetryOtlpPropagator.BUGTRACK_BAGGAGE_KEY)
    assertNull(baggage)
  }

  @Test
  fun `ignores incoming headers when strict continuation rejects org id`() {
    BugTrack.init { options ->
      options.dsn = "https://key@o2.ingest.bugtracking.io/123"
      options.isStrictTraceContinuation = true
    }
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier: Map<String, String> =
      mapOf(
        "bugtracking-trace" to "f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1",
        "baggage" to "bugtracking-trace_id=f9118105af4a2d42b4124532cd1065ff,bugtracking-org_id=1",
      )

    val newContext = propagator.extract(Context.root(), carrier, MapGetter())

    assertFalse(Span.fromContext(newContext).spanContext.isValid)
    assertNull(newContext.get(OpenTelemetryOtlpPropagator.BUGTRACK_BAGGAGE_KEY))
  }

  @Test
  fun `uses incoming headers`() {
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier: Map<String, String> =
      mapOf(
        "bugtracking-trace" to "f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1",
        "baggage" to
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      )

    val newContext = propagator.extract(Context.root(), carrier, MapGetter())

    val span = Span.fromContext(newContext)
    assertTrue(span.spanContext.isValid)
    assertEquals("f9118105af4a2d42b4124532cd1065ff", span.spanContext.traceId)
    assertEquals("424cffc8f94feeee", span.spanContext.spanId)

    val baggage = newContext.get(OpenTelemetryOtlpPropagator.BUGTRACK_BAGGAGE_KEY)
    assertEquals("production", baggage?.environment)
  }

  @Test
  fun `extract sets sampled trace flag when bugtracking-trace has sampled=0`() {
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier: Map<String, String> =
      mapOf(
        "bugtracking-trace" to "f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-0",
        "baggage" to
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=false,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      )

    val newContext = propagator.extract(Context.root(), carrier, MapGetter())

    val span = Span.fromContext(newContext)
    assertTrue(span.spanContext.isValid)
    assertFalse(span.spanContext.traceFlags.isSampled)
  }

  @Test
  fun `extract sets sampled trace flag when bugtracking-trace has no sampling decision`() {
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier: Map<String, String> =
      mapOf(
        "bugtracking-trace" to "f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee",
        "baggage" to
          "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      )

    val newContext = propagator.extract(Context.root(), carrier, MapGetter())

    val span = Span.fromContext(newContext)
    assertTrue(span.spanContext.isValid)
    assertTrue(span.spanContext.traceFlags.isSampled)
  }

  @Test
  fun `extract does not store baggage in context when baggage header is missing`() {
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier: Map<String, String> =
      mapOf("bugtracking-trace" to "f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1")

    val newContext = propagator.extract(Context.root(), carrier, MapGetter())

    val span = Span.fromContext(newContext)
    assertTrue(span.spanContext.isValid)

    val baggage = newContext.get(OpenTelemetryOtlpPropagator.BUGTRACK_BAGGAGE_KEY)
    assertNull(baggage)
  }

  @Test
  fun `injects headers`() {
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier = mutableMapOf<String, String>()

    val otelSpanContext =
      SpanContext.create(
        "f9118105af4a2d42b4124532cd1065ff",
        "424cffc8f94feeee",
        TraceFlags.getSampled(),
        TraceState.getDefault(),
      )
    val otelSpan = Span.wrap(otelSpanContext)
    val baggage =
      Baggage.fromHeader(
        "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      )
    val context =
      Context.root().with(otelSpan).with(OpenTelemetryOtlpPropagator.BUGTRACK_BAGGAGE_KEY, baggage)

    propagator.inject(context, carrier, MapSetter())

    assertEquals("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1", carrier["bugtracking-trace"])
    assertEquals(
      "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      carrier["baggage"],
    )
  }

  @Test
  fun `injects headers if URL in span attributes matches tracePropagationTargets`() {
    BugTrack.init { options ->
      options.dsn = "https://key@bugtracking.io/proj"
      options.setTracePropagationTargets(listOf("bugtracking.io"))
    }
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier = mutableMapOf<String, String>()
    val tracerProvider =
      SdkTracerProvider.builder()
        .addSpanProcessor(SimpleSpanProcessor.create(SpanExporter.composite()))
        .build()
    val otelSpan =
      tracerProvider
        .get("test")
        .spanBuilder("test")
        .setAttribute("url.full", "https://bugtracking.io/api/0/")
        .startSpan()
    val baggage =
      Baggage.fromHeader(
        "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      )

    try {
      val context =
        Context.root().with(otelSpan).with(OpenTelemetryOtlpPropagator.BUGTRACK_BAGGAGE_KEY, baggage)

      propagator.inject(context, carrier, MapSetter())
    } finally {
      otelSpan.end()
      tracerProvider.shutdown()
    }

    assertEquals(
      "${otelSpan.spanContext.traceId}-${otelSpan.spanContext.spanId}-1",
      carrier["bugtracking-trace"],
    )
    assertEquals(
      "bugtracking-environment=production,bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=df71f5972f754b4c85af13ff5c07017d",
      carrier["baggage"],
    )
  }

  @Test
  fun `does not inject headers if URL in span attributes does not match tracePropagationTargets`() {
    BugTrack.init { options ->
      options.dsn = "https://key@bugtracking.io/proj"
      options.setTracePropagationTargets(listOf("github.com"))
    }
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier = mutableMapOf<String, String>()
    val tracerProvider =
      SdkTracerProvider.builder()
        .addSpanProcessor(SimpleSpanProcessor.create(SpanExporter.composite()))
        .build()
    val otelSpan =
      tracerProvider
        .get("test")
        .spanBuilder("test")
        .setAttribute("url.full", "https://bugtracking.io/api/0/")
        .startSpan()

    try {
      propagator.inject(Context.root().with(otelSpan), carrier, MapSetter())
    } finally {
      otelSpan.end()
      tracerProvider.shutdown()
    }

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `injects headers if tracePropagationTargets is restricted and URL is unavailable`() {
    BugTrack.init { options ->
      options.dsn = "https://key@bugtracking.io/proj"
      options.setTracePropagationTargets(listOf("bugtracking.io"))
    }
    val propagator = OpenTelemetryOtlpPropagator()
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

    assertEquals("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1", carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `does not inject headers when no span in context`() {
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier = mutableMapOf<String, String>()

    propagator.inject(Context.root(), carrier, MapSetter())

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `does not inject headers when span is invalid`() {
    val propagator = OpenTelemetryOtlpPropagator()
    val carrier = mutableMapOf<String, String>()

    propagator.inject(Context.root().with(Span.getInvalid()), carrier, MapSetter())

    assertNull(carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }

  @Test
  fun `does not inject baggage header when baggage is missing from context`() {
    val propagator = OpenTelemetryOtlpPropagator()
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

    assertEquals("f9118105af4a2d42b4124532cd1065ff-424cffc8f94feeee-1", carrier["bugtracking-trace"])
    assertNull(carrier["baggage"])
  }
}

class MapGetter : TextMapGetter<Map<String, String>> {
  override fun keys(carrier: Map<String, String>): MutableIterable<String> {
    return carrier.keys.toMutableList()
  }

  override fun get(carrier: Map<String, String>?, key: String): String? {
    return carrier?.get(key)
  }
}

class MapSetter : TextMapSetter<MutableMap<String, String>> {
  override fun set(carrier: MutableMap<String, String>?, key: String, value: String) {
    carrier?.put(key, value)
  }
}
