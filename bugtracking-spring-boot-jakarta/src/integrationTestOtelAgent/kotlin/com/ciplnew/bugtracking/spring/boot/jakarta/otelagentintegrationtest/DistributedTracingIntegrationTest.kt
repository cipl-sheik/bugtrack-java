package com.ciplnew.bugtracking.spring.boot.jakarta.otelagentintegrationtest

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.test.transaction
import kotlin.random.Random
import kotlin.test.Test
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod

/**
 * Sends requests that continue an incoming trace, and checks that both the request's transaction
 * and the one for the app's own outgoing request carry the trace.
 */
class DistributedTracingIntegrationTest : IntegrationTest() {

  @Test
  fun `sampled trace continues through the outgoing request`() {
    val traceId = BugTrackId()
    val status =
      get(
        "/tracing/1",
        bugtrackingTrace = "$traceId-424cffc8f94feeee-1",
        baggage =
          "bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=$traceId,bugtracking-transaction=HTTP%20GET",
      )
    assertThat(status).isEqualTo(500)

    val incoming = awaitTransaction("GET /tracing/{id}", traceId).transaction()!!
    assertThat(incoming.request?.url).endsWith("/tracing/1")
    awaitTransaction("GET /person/{id}", traceId)
  }

  @Test
  fun `unsampled trace sends no transactions`() {
    val traceId = BugTrackId()
    // An id only this request uses, because a mishandled header could start a trace of its own.
    val id = Random.nextLong(2, Long.MAX_VALUE)
    val status =
      get(
        "/tracing/$id",
        bugtrackingTrace = "$traceId-424cffc8f94feeee-0",
        baggage =
          "bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=false,bugtracking-trace_id=$traceId,bugtracking-transaction=HTTP%20GET",
      )
    assertThat(status).isEqualTo(500)

    // Ten times the app's batch delay, so the request's spans would have been exported.
    server.assertNoEnvelope(millis = 1_000) { isForRequest(it, id) }
  }

  @Test
  fun `sample_rand generated for baggage without one is propagated`() {
    val traceId = BugTrackId()
    val status =
      get(
        "/tracing/1",
        bugtrackingTrace = "$traceId-424cffc8f94feeee-1",
        baggage =
          "bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=$traceId,bugtracking-transaction=HTTP%20GET",
      )
    assertThat(status).isEqualTo(500)

    val incoming = awaitTransaction("GET /tracing/{id}", traceId).header.traceContext!!
    val outgoing = awaitTransaction("GET /person/{id}", traceId).header.traceContext!!
    assertThat(incoming.traceId).isEqualTo(traceId)
    assertThat(outgoing.traceId).isEqualTo(traceId)
    assertThat(incoming.sampleRand).isNotNull()
    assertThat(outgoing.sampleRand).isEqualTo(incoming.sampleRand)
  }

  @Test
  fun `deferred sampling decision updates the propagated sample_rate`() {
    val traceId = BugTrackId()
    val status =
      get(
        "/tracing/1",
        bugtrackingTrace = "$traceId-424cffc8f94feeee",
        baggage =
          "bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rate=0.5,bugtracking-trace_id=$traceId,bugtracking-transaction=HTTP%20GET",
      )
    assertThat(status).isEqualTo(500)

    val incoming = awaitTransaction("GET /tracing/{id}", traceId).header.traceContext!!
    val outgoing = awaitTransaction("GET /person/{id}", traceId).header.traceContext!!
    assertThat(incoming.traceId).isEqualTo(traceId)
    assertThat(outgoing.traceId).isEqualTo(traceId)
    assertThat(incoming.sampleRate).isNotEqualTo("0.5")
    assertThat(outgoing.sampleRate).isEqualTo(incoming.sampleRate)
  }

  @Test
  fun `sampled trace continues through an outgoing POST`() {
    val traceId = BugTrackId()
    val headers =
      traceHeaders(
        bugtrackingTrace = "$traceId-424cffc8f94feeee-1",
        baggage =
          "bugtracking-public_key=502f25099c204a2fbf4cb16edc5975d1,bugtracking-sample_rand=0.456789,bugtracking-sample_rate=0.5,bugtracking-sampled=true,bugtracking-trace_id=$traceId,bugtracking-transaction=HTTP%20GET",
      )
    val response =
      restTemplate.postForEntity(
        "/tracing/",
        HttpEntity(Person("firstA", "lastB"), headers),
        Person::class.java,
      )
    assertThat(response.statusCode.value()).isEqualTo(200)
    assertThat(response.body!!.firstName).isEqualTo("firstA")
    assertThat(response.body!!.lastName).isEqualTo("lastB")

    awaitTransaction("POST /tracing/", traceId)
    awaitTransaction("POST /person/", traceId)
  }

  private fun get(path: String, bugtrackingTrace: String, baggage: String): Int =
    restTemplate
      .exchange(
        path,
        HttpMethod.GET,
        HttpEntity<Void>(traceHeaders(bugtrackingTrace, baggage)),
        String::class.java,
      )
      .statusCode
      .value()

  private fun traceHeaders(bugtrackingTrace: String, baggage: String): HttpHeaders =
    HttpHeaders().apply {
      set("bugtracking-trace", bugtrackingTrace)
      set("baggage", baggage)
    }

  private fun awaitTransaction(name: String, traceId: BugTrackId): BugTrackEnvelope =
    server.awaitEnvelope {
      isTransaction(it, name, traceId)
    }

  /** Whether [envelope] is a transaction for `/tracing/[id]` or the `/person/[id]` it calls. */
  private fun isForRequest(envelope: BugTrackEnvelope, id: Long): Boolean {
    val url = envelope.transaction()?.request?.url ?: return false
    return url.endsWith("/tracing/$id") || url.endsWith("/person/$id")
  }

  private fun isTransaction(envelope: BugTrackEnvelope, name: String, traceId: BugTrackId): Boolean {
    val transaction = envelope.transaction() ?: return false
    return transaction.transaction == name && transaction.contexts.trace?.traceId == traceId
  }
}
