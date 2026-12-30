package com.ciplnew.bugtracking.spring.jakarta.integrationtest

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

class PersonIntegrationTest : IntegrationTest() {

  @Test
  fun `failed request reports the error with its request, the transaction and logs`() {
    val response = restTemplate.getForEntity("/person/11", String::class.java)
    assertThat(response.statusCode.value()).isEqualTo(500)
    BugTrack.flush(5000)

    val error =
      server
        .awaitEnvelope {
          it.event()?.exceptions?.any { e -> e.value == "Something went wrong [id=11]" } == true
        }
        .event()!!
    assertThat(error.hasFlag("my-feature-flag", true)).isTrue()
    // Without Spring Boot, BugTrack's servlet container initializer registers BugTrackSpringFilter,
    // which attaches the request.
    assertThat(error.request?.url).endsWith("/person/11")

    val transaction =
      server.awaitEnvelope { it.transaction()?.transaction == "GET /person/{id}" }.transaction()!!
    assertThat(transaction.contexts.trace?.operation).isEqualTo("http.server")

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
  fun `creating a person starts a profile linked to the transaction`() {
    val response =
      restTemplate.postForEntity("/person/", Person("firstA", "lastB"), Person::class.java)
    assertThat(response.statusCode.value()).isEqualTo(200)
    assertThat(response.body!!.firstName).isEqualTo("firstA")
    assertThat(response.body!!.lastName).isEqualTo("lastB")

    val transaction =
      server.awaitEnvelope { it.transaction()?.transaction == "POST /person/" }.transaction()!!
    val profilerId = transaction.contexts.profile?.profilerId
    assertThat(profilerId).isNotNull()
    server.awaitEnvelope(timeoutMillis = 30_000) { it.profileChunk()?.profilerId == profilerId }
  }
}
