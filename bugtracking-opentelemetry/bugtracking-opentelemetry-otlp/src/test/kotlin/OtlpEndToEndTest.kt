package com.ciplnew.bugtracking.opentelemetry.otlp

import com.google.common.truth.Truth.assertThat
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.trace.SdkTracerProvider
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor
import io.opentelemetry.sdk.trace.export.SpanExporter
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.test.MockBugTrackServer
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasMetric
import com.ciplnew.bugtracking.test.initForTest
import com.ciplnew.bugtracking.test.logs
import com.ciplnew.bugtracking.test.metrics
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * An app that exports its OpenTelemetry spans over OTLP and reports everything else to BugTrack, as
 * the console OTLP sample does.
 */
class OtlpEndToEndTest {
  private val server = MockBugTrackServer()
  private val openTelemetry =
    OpenTelemetrySdk.builder()
      .setTracerProvider(
        SdkTracerProvider.builder()
          .addSpanProcessor(SimpleSpanProcessor.create(SpanExporter.composite()))
          .build(),
      )
      .build()

  @AfterTest
  fun teardown() {
    BugTrack.close()
    openTelemetry.close()
    server.close()
  }

  @Test
  fun `an event inside an OpenTelemetry span is linked to it`() {
    initForTest {
      it.dsn = server.dsn
      it.logs.isEnabled = true
      it.addEventProcessor(OpenTelemetryOtlpEventProcessor())
    }

    val span = openTelemetry.getTracer("otlp-end-to-end-test").spanBuilder("otelSpan").startSpan()
    span.makeCurrent().use {
      BugTrack.captureMessage("this message is connected to the outerSpan")
      BugTrack.logger().error("Some error log message")
      BugTrack.metrics().count("invocations")
    }
    span.end()
    BugTrack.flush(5000)

    val event =
      server
        .awaitEnvelope {
          it.event()?.message?.formatted == "this message is connected to the outerSpan"
        }
        .event()!!
    // The span's trace goes over OTLP, so the event points to it rather than to a BugTrack span.
    val trace = event.contexts.trace!!
    assertThat(trace.traceId.toString()).isEqualTo(span.spanContext.traceId)
    assertThat(trace.spanId.toString()).isEqualTo(span.spanContext.spanId)

    val logs = server.awaitEnvelope { it.logs() != null }.logs()!!
    assertThat(logs.items.map { it.body }).contains("Some error log message")

    val metrics = server.awaitEnvelope { it.metrics() != null }.metrics()!!
    assertThat(metrics.hasMetric("invocations", "counter", 1.0)).isTrue()
  }
}
