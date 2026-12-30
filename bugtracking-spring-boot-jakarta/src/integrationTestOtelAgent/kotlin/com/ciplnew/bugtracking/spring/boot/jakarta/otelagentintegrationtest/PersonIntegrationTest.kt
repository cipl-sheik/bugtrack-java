package com.ciplnew.bugtracking.spring.boot.jakarta.otelagentintegrationtest

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.protocol.FeatureFlag
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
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

class PersonIntegrationTest : IntegrationTest() {

  @Test
  fun `failed request reports errors, spans with their flags, and logs`() {
    val response = restTemplate.getForEntity("/person/11", String::class.java)
    assertThat(response.statusCode.value()).isEqualTo(500)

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

    val transactionEnvelope = server.awaitEnvelope {
      it.transaction()?.let { t ->
        t.transaction == "GET /person/{id}" && t.request?.url?.endsWith("/person/11") == true
      } == true
    }
    // Whichever initializes BugTrack names the SDK, which shows that each mode takes its own path.
    assertThat(transactionEnvelope.header.sdkVersion!!.name)
      .isEqualTo(
        if (AgentApp.autoInit) "bugtracking.java.opentelemetry.agent"
        else "bugtracking.java.spring-boot.jakarta",
      )
    val transaction = transactionEnvelope.transaction()!!
    assertThat(
        transaction.hasOp(
          "http.server",
          FeatureFlag("flag.evaluation.transaction-feature-flag", true),
        ),
      )
      .isTrue()
    assertThat(
        transaction.hasSpanWithOp(
          "spanCreatedThroughOtelApi",
          FeatureFlag("flag.evaluation.my-feature-flag", true),
        ),
      )
      .isTrue()
    assertThat(transaction.hasSpanWithOp("spanCreatedThroughBugTrackApi")).isTrue()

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
  fun `creating a person traces the OpenTelemetry, BugTrack and database spans`() {
    assertCreatingPersonIsTraced(HttpHeaders())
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

  @Test
  fun `incoming trace without a sampled flag is traced`() {
    val traceId = BugTrackId()
    assertCreatingPersonIsTraced(traceHeaders("$traceId-424cffc8f94feeee", traceId), traceId)
  }

  @Test
  fun `incoming sampled trace is traced`() {
    val traceId = BugTrackId()
    assertCreatingPersonIsTraced(traceHeaders("$traceId-424cffc8f94feeee-1", traceId), traceId)
  }

  private fun assertCreatingPersonIsTraced(headers: HttpHeaders, traceId: BugTrackId? = null) {
    val response =
      restTemplate.postForEntity(
        "/person/",
        HttpEntity(Person("firstA", "lastB"), headers),
        Person::class.java,
      )
    assertThat(response.statusCode.value()).isEqualTo(200)
    assertThat(response.body!!.firstName).isEqualTo("firstA")
    assertThat(response.body!!.lastName).isEqualTo("lastB")

    val transaction = awaitCreateTransaction(traceId)
    assertThat(transaction.hasSpanWithOp("spanCreatedThroughOtelApi")).isTrue()
    assertThat(transaction.hasSpanWithOp("spanCreatedThroughBugTrackApi")).isTrue()
    assertThat(
        transaction.hasSpanWithOpAndDescription(
          "db",
          "insert into person (firstName, lastName) values (?, ?)",
        ),
      )
      .isTrue()
  }

  private fun awaitCreateTransaction(traceId: BugTrackId?): BugTrackTransaction =
    server
      .awaitEnvelope {
        it.transaction()?.let { t ->
          t.transaction == "POST /person/" &&
            (traceId == null || t.contexts.trace?.traceId == traceId)
        } == true
      }
      .transaction()!!

  private fun traceHeaders(bugtrackingTrace: String, traceId: BugTrackId): HttpHeaders =
    HttpHeaders().apply {
      set("bugtracking-trace", bugtrackingTrace)
      set(
        "baggage",
        "bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rate=1,bugtracking-trace_id=$traceId,bugtracking-transaction=HTTP%20GET",
      )
    }
}
