package com.ciplnew.bugtracking.spring.boot4.otlpintegrationtest

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.protocol.FeatureFlag
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasFlag
import com.ciplnew.bugtracking.test.hasLogWithAttribute
import com.ciplnew.bugtracking.test.hasLogWithBody
import com.ciplnew.bugtracking.test.hasOp
import com.ciplnew.bugtracking.test.hasSpanWithOp
import com.ciplnew.bugtracking.test.hasSpanWithOpAndDescription
import com.ciplnew.bugtracking.test.logs
import com.ciplnew.bugtracking.test.profileChunk
import com.ciplnew.bugtracking.test.transaction
import kotlin.test.Test
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod

class PersonIntegrationTest : IntegrationTest() {

  @Test
  fun `error in a request is linked to the request's OpenTelemetry trace`() {
    val traceId = BugTrackId().toString()
    val headers = HttpHeaders().apply { set("traceparent", "00-$traceId-00f067aa0ba902b7-01") }
    val response =
      restTemplate.exchange(
        "/person/2",
        HttpMethod.GET,
        HttpEntity<Void>(headers),
        String::class.java,
      )
    assertThat(response.statusCode.value()).isEqualTo(500)
    BugTrack.flush(5000)

    // OpenTelemetry continues the incoming trace, and OpenTelemetryOtlpEventProcessor puts its span
    // on
    // the event, so the error points at the trace that OTLP exports.
    server.awaitEnvelope {
      it.event()?.let { event ->
        event.exceptions?.any { e -> e.value == "Something went wrong [id=2]" } == true &&
          event.contexts.trace?.traceId?.toString() == traceId
      } == true
    }
  }

  @Test
  fun `failed request reports errors, the transaction and logs`() {
    val response = restTemplate.getForEntity("/person/11", String::class.java)
    assertThat(response.statusCode.value()).isEqualTo(500)
    BugTrack.flush(5000)

    val logged =
      server
        .awaitEnvelope { it.event()?.message?.formatted == "Trying person with id=11" }
        .event()!!
    assertThat(logged.hasFlag("my-feature-flag", true)).isTrue()

    val thrown =
      server
        .awaitEnvelope {
          it.event()?.exceptions?.any { e -> e.value == "Something went wrong [id=11]" } == true
        }
        .event()!!
    assertThat(thrown.hasFlag("my-feature-flag", true)).isTrue()

    val transaction =
      server
        .awaitEnvelope {
          it.transaction()?.let { t ->
            t.transaction == "GET /person/{id}" && t.request?.url?.endsWith("/person/11") == true
          } == true
        }
        .transaction()!!
    assertThat(
        transaction.hasOp(
          "http.server",
          FeatureFlag("flag.evaluation.transaction-feature-flag", true),
        ),
      )
      .isTrue()
    assertThat(
        transaction.hasSpanWithOp(
          "spanCreatedThroughBugTrackApi",
          FeatureFlag("flag.evaluation.my-feature-flag", true),
        ),
      )
      .isTrue()

    val logs =
      server
        .awaitEnvelope {
          it.logs()?.items?.any { log -> log.body == "warn BugTrack logging" } == true
        }
        .logs()!!
    assertThat(logs.hasLogWithBody("error BugTrack logging")).isTrue()
    assertThat(logs.hasLogWithBody("hello there world!")).isTrue()
    assertThat(logs.hasLogWithAttribute("warn BugTrack logging", "user.type", "admin")).isTrue()
    assertThat(logs.hasLogWithAttribute("warn BugTrack logging", "feature.version", 2)).isTrue()
    assertThat(logs.hasLogWithAttribute("warn BugTrack logging", "debug.enabled", true)).isTrue()
  }

  @Test
  fun `creating a person traces the service method and the query`() {
    val response =
      restTemplate.postForEntity("/person/", Person("firstA", "lastB"), Person::class.java)
    assertThat(response.statusCode.value()).isEqualTo(200)
    assertThat(response.body!!.firstName).isEqualTo("firstA")
    assertThat(response.body!!.lastName).isEqualTo("lastB")

    val transaction =
      server.awaitEnvelope { it.transaction()?.transaction == "POST /person/" }.transaction()!!
    assertThat(transaction.hasSpanWithOp("PersonService.create")).isTrue()
    assertThat(
        transaction.hasSpanWithOpAndDescription(
          "db.query",
          "insert into person (firstName, lastName) values (?, ?)",
        ),
      )
      .isTrue()
  }

  @Test
  fun `creating a person starts a profile linked to the transaction`() {
    val response =
      restTemplate.postForEntity("/person/", Person("firstA", "lastB"), Person::class.java)
    assertThat(response.statusCode.value()).isEqualTo(200)

    val transaction =
      server.awaitEnvelope { it.transaction()?.transaction == "POST /person/" }.transaction()!!
    val profilerId = transaction.contexts.profile?.profilerId
    assertThat(profilerId).isNotNull()
    server.awaitEnvelope(timeoutMillis = 30_000) { it.profileChunk()?.profilerId == profilerId }
  }
}
