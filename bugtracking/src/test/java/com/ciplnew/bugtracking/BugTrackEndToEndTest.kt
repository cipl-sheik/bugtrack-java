package com.ciplnew.bugtracking

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.protocol.Message
import com.ciplnew.bugtracking.test.MockBugTrackServer
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasFlag
import com.ciplnew.bugtracking.test.hasMetric
import com.ciplnew.bugtracking.test.hasMetricWithAttribute
import com.ciplnew.bugtracking.test.initForTest
import com.ciplnew.bugtracking.test.metrics
import com.ciplnew.bugtracking.test.transaction
import kotlin.test.AfterTest
import kotlin.test.Test

/** Reports through the APIs an app uses without integrations, over the real HTTP transport. */
class BugTrackEndToEndTest {
  private val server = MockBugTrackServer()

  @AfterTest
  fun teardown() {
    BugTrack.close()
    server.close()
  }

  @Test
  fun `events, a transaction and metrics reach BugTrack`() {
    initForTest {
      it.dsn = server.dsn
      it.tracesSampleRate = 1.0
      it.beforeBreadcrumb = BugTrackOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
        if (breadcrumb.message == "bad breadcrumb") null else breadcrumb
      }
    }
    BugTrack.addBreadcrumb("bad breadcrumb")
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
    transaction.startChild("child").finish()
    transaction.finish()
    BugTrack.flush(5000)

    val fatal =
      server.awaitEnvelope { it.event()?.message?.formatted == "Fatal message!" }.event()!!
    assertThat(fatal.level).isEqualTo(BugTrackLevel.FATAL)
    assertThat(fatal.breadcrumbs!!.map { it.message }).contains("Processed by the event processor")
    assertThat(fatal.breadcrumbs!!.map { it.message }).doesNotContain("bad breadcrumb")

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

    val metrics = server.awaitEnvelope { it.metrics() != null }.metrics()!!
    assertThat(metrics.hasMetric("countMetric", "counter", 1.0)).isTrue()
    assertThat(metrics.hasMetric("gaugeMetric", "gauge", 5.0)).isTrue()
    assertThat(metrics.hasMetric("distributionMetric", "distribution", 7.0)).isTrue()
    assertThat(metrics.hasMetricWithAttribute("countMetric", "user.type", "admin")).isTrue()
    assertThat(metrics.hasMetricWithAttribute("countMetric", "feature.version", 2)).isTrue()
  }
}
