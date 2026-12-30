package com.ciplnew.bugtracking.opentelemetry.agentless

import com.google.common.truth.Truth.assertThat
import io.opentelemetry.api.GlobalOpenTelemetry
import io.opentelemetry.sdk.OpenTelemetrySdk
import io.opentelemetry.sdk.autoconfigure.AutoConfiguredOpenTelemetrySdk
import com.ciplnew.bugtracking.Breadcrumb
import com.ciplnew.bugtracking.EventProcessor
import com.ciplnew.bugtracking.Hint
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.protocol.Message
import com.ciplnew.bugtracking.test.MockBugTrackServer
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasFlag
import com.ciplnew.bugtracking.test.hasMetric
import com.ciplnew.bugtracking.test.hasMetricWithAttribute
import com.ciplnew.bugtracking.test.metrics
import com.ciplnew.bugtracking.test.profileChunk
import com.ciplnew.bugtracking.test.transaction
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * Sets BugTrack up the way an app without the agent does: the OpenTelemetry SDK's autoconfiguration
 * loads BugTrack's customizer, which initializes BugTrack and has it trace through OpenTelemetry.
 */
class AgentlessEndToEndTest {
  private val server = MockBugTrackServer()
  private var openTelemetry: OpenTelemetrySdk? = null

  @AfterTest
  fun teardown() {
    openTelemetry?.close()
    GlobalOpenTelemetry.resetForTest()
    BugTrack.close()
    server.close()
    BUGTRACK_PROPERTIES.forEach { System.clearProperty(it) }
  }

  @Test
  fun `BugTrack set up by OpenTelemetry reports events, a profiled transaction, OpenTelemetry spans and metrics`() {
    // The customizer's BugTrack.init reads these as external configuration.
    System.setProperty("bugtracking.dsn", server.dsn)
    System.setProperty("bugtracking.traces-sample-rate", "1.0")
    System.setProperty("bugtracking.profile-session-sample-rate", "1.0")
    System.setProperty("bugtracking.profile-lifecycle", "TRACE")
    // The profiler rejects a traces path with a dot anywhere in it, which the module's absolute
    // path can have.
    System.setProperty(
      "bugtracking.profiling-traces-dir-path",
      "${System.getProperty("java.io.tmpdir")}/bugtracking-agentless-end-to-end-test",
    )
    val openTelemetry =
      AutoConfiguredOpenTelemetrySdk.builder()
        .setResultAsGlobal()
        .addPropertiesSupplier {
          mapOf(
            "otel.logs.exporter" to "none",
            "otel.metrics.exporter" to "none",
            "otel.traces.exporter" to "none",
          )
        }
        .build()
        .openTelemetrySdk
    this.openTelemetry = openTelemetry

    BugTrack.configureScope {
      it.addEventProcessor(
        object : EventProcessor {
          override fun process(event: BugTrackEvent, hint: Hint): BugTrackEvent = event.apply {
            if ((level?.ordinal ?: 0) > BugTrackLevel.INFO.ordinal) {
              addBreadcrumb(Breadcrumb("Processed by the event processor"))
            }
          }
        },
      )
    }
    BugTrack.withScope {
      it.level = BugTrackLevel.FATAL
      BugTrack.captureMessage("Fatal message!")
    }
    BugTrack.captureMessage("Some warning!", BugTrackLevel.WARNING)
    BugTrack.addFeatureFlag("my-feature-flag", true)
    BugTrack.setAttribute("user.type", "admin")
    BugTrack.setAttribute("feature.version", 2)
    BugTrack.metrics().count("countMetric")
    BugTrack.metrics().gauge("gaugeMetric", 5.0)
    BugTrack.metrics().distribution("distributionMetric", 7.0)
    BugTrack.captureException(RuntimeException("Some error!"))
    BugTrack.captureEvent(
      BugTrackEvent().apply {
        message = Message().apply { message = "Detailed event" }
        fingerprints = listOf("NewClientDebug")
        level = BugTrackLevel.DEBUG
      },
    )
    repeat(10) { i ->
      BugTrack.captureEvent(
        BugTrackEvent().apply { message = Message().apply { message = "event $i" } },
      )
    }
    val transaction = BugTrack.startTransaction("transaction name", "op")
    val span = transaction.startChild("child")
    Thread.sleep(100)
    span.finish()
    transaction.finish()
    // A span started through the OpenTelemetry API only reaches BugTrack if the customizer wired
    // BugTrack's span processor into the SDK.
    val otelSpan =
      GlobalOpenTelemetry.getTracer("agentless-test").spanBuilder("otel span").startSpan()
    otelSpan.end()
    BugTrack.flush(5000)
    // BugTrack exports OpenTelemetry spans in batches every 5 seconds.
    openTelemetry.sdkTracerProvider.forceFlush().join(5, TimeUnit.SECONDS)

    val fatal =
      server.awaitEnvelope { it.event()?.message?.formatted == "Fatal message!" }.event()!!
    assertThat(fatal.level).isEqualTo(BugTrackLevel.FATAL)
    assertThat(fatal.breadcrumbs!!.map { it.message }).contains("Processed by the event processor")

    val warning =
      server.awaitEnvelope { it.event()?.message?.formatted == "Some warning!" }.event()!!
    assertThat(warning.level).isEqualTo(BugTrackLevel.WARNING)

    val error =
      server
        .awaitEnvelope { it.event()?.exceptions?.any { e -> e.value == "Some error!" } == true }
        .event()!!
    assertThat(error.exceptions!!.map { it.type to it.value })
      .contains("RuntimeException" to "Some error!")
    assertThat(error.hasFlag("my-feature-flag", true)).isTrue()

    val detailed =
      server.awaitEnvelope { it.event()?.message?.message == "Detailed event" }.event()!!
    assertThat(detailed.fingerprints).containsExactly("NewClientDebug")
    assertThat(detailed.level).isEqualTo(BugTrackLevel.DEBUG)

    repeat(10) { i -> server.awaitEnvelope { it.event()?.message?.message == "event $i" } }

    val sent =
      server.awaitEnvelope { it.transaction()?.transaction == "transaction name" }.transaction()!!
    assertThat(sent.spans.map { it.op }).contains("child")
    val otelTransaction =
      server.awaitEnvelope { it.transaction()?.transaction == "otel span" }.transaction()!!
    assertThat(otelTransaction.contexts.trace!!.traceId.toString())
      .isEqualTo(otelSpan.spanContext.traceId)
    val profilerId = sent.contexts.profile?.profilerId
    assertThat(profilerId).isNotNull()
    server.awaitEnvelope(timeoutMillis = 30_000) { it.profileChunk()?.profilerId == profilerId }

    val metrics = server.awaitEnvelope { it.metrics() != null }.metrics()!!
    assertThat(metrics.hasMetric("countMetric", "counter", 1.0)).isTrue()
    assertThat(metrics.hasMetric("gaugeMetric", "gauge", 5.0)).isTrue()
    assertThat(metrics.hasMetric("distributionMetric", "distribution", 7.0)).isTrue()
    assertThat(metrics.hasMetricWithAttribute("countMetric", "user.type", "admin")).isTrue()
    assertThat(metrics.hasMetricWithAttribute("countMetric", "feature.version", 2)).isTrue()
  }

  private companion object {
    val BUGTRACK_PROPERTIES =
      listOf(
        "bugtracking.dsn",
        "bugtracking.traces-sample-rate",
        "bugtracking.profile-session-sample-rate",
        "bugtracking.profile-lifecycle",
        "bugtracking.profiling-traces-dir-path",
      )
  }
}
