package com.ciplnew.bugtracking.spring.boot.jakarta.webfluxintegrationtest

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasFlag
import com.ciplnew.bugtracking.test.hasLogWithAttribute
import com.ciplnew.bugtracking.test.hasLogWithBody
import com.ciplnew.bugtracking.test.logs
import com.ciplnew.bugtracking.test.profileChunk
import com.ciplnew.bugtracking.test.transaction
import kotlin.test.Test

class PersonWebfluxIntegrationTest : WebfluxIntegrationTest() {

  @Test
  fun `failed request reports the error, the transaction and logs`() {
    val response = restTemplate.getForEntity("/person/1", String::class.java)
    assertThat(response.statusCode.value()).isEqualTo(500)
    BugTrack.flush(5000)

    val thrown =
      server
        .awaitEnvelope {
          it.event()?.exceptions?.any { e -> e.value == "Something went wrong [id=1]" } == true
        }
        .event()!!
    assertThat(thrown.hasFlag("my-feature-flag", true)).isTrue()

    val transaction =
      server.awaitEnvelope { it.transaction()?.transaction == "GET /person/{id}" }.transaction()!!
    assertThat(transaction.contexts.trace!!.operation).isEqualTo("http.server")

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
  fun `creating a person on another thread is traced`() {
    val response =
      restTemplate.postForEntity("/person/", Person("firstA", "lastB"), Person::class.java)
    assertThat(response.statusCode.value()).isEqualTo(200)
    assertThat(response.body!!.firstName).isEqualTo("firstA")
    assertThat(response.body!!.lastName).isEqualTo("lastB")

    val transaction =
      server.awaitEnvelope { it.transaction()?.transaction == "POST /person/" }.transaction()!!
    assertThat(transaction.contexts.trace!!.operation).isEqualTo("http.server")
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
