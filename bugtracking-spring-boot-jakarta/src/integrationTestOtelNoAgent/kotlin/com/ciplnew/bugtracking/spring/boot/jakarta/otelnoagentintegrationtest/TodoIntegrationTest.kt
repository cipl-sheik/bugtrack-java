package com.ciplnew.bugtracking.spring.boot.jakarta.otelnoagentintegrationtest

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import com.ciplnew.bugtracking.test.hasSpanWithOp
import com.ciplnew.bugtracking.test.hasSpanWithOpAndDescription
import com.ciplnew.bugtracking.test.transaction
import kotlin.test.Test
import org.springframework.boot.test.web.server.LocalServerPort

class TodoIntegrationTest : IntegrationTest() {
  @LocalServerPort private var port = 0

  @Test
  fun `RestTemplate request is traced inside OpenTelemetry and BugTrack spans`() {
    val transaction = fetchTodo("/todo/1", "GET /todo/{id}")
    assertThat(transaction.hasSpanWithOp("todoSpanOtelApi")).isTrue()
    assertThat(transaction.hasSpanWithOp("todoSpanBugTrackApi")).isTrue()
  }

  @Test
  fun `WebClient request is traced`() {
    fetchTodo("/todo-webclient/1", "GET /todo-webclient/{id}")
  }

  @Test
  fun `RestClient request is traced inside OpenTelemetry and BugTrack spans`() {
    val transaction = fetchTodo("/todo-restclient/1", "GET /todo-restclient/{id}")
    assertThat(transaction.hasSpanWithOp("todoRestClientSpanOtelApi")).isTrue()
    assertThat(transaction.hasSpanWithOp("todoRestClientSpanBugTrackApi")).isTrue()
  }

  /** Fetches a todo through [path] and returns the request's transaction, with its client span. */
  private fun fetchTodo(path: String, transactionName: String): BugTrackTransaction {
    val response = restTemplate.getForEntity(path, Todo::class.java)
    assertThat(response.statusCode.value()).isEqualTo(200)
    assertThat(response.body!!.title).isEqualTo("delectus aut autem")

    val transaction =
      server.awaitEnvelope { it.transaction()?.transaction == transactionName }.transaction()!!
    assertThat(
        transaction.hasSpanWithOpAndDescription(
          "http.client",
          "GET http://localhost:$port/stub/todos/1",
        ),
      )
      .isTrue()
    return transaction
  }
}
