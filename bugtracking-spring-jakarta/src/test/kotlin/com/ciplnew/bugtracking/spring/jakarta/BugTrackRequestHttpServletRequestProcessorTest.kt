package com.ciplnew.bugtracking.spring.jakarta

import com.ciplnew.bugtracking.Hint
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.TransactionContext.DEFAULT_TRANSACTION_NAME
import com.ciplnew.bugtracking.spring.jakarta.tracing.SpringMvcTransactionNameProvider
import com.ciplnew.bugtracking.spring.jakarta.tracing.TransactionNameProvider
import jakarta.servlet.http.HttpServletRequest
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import org.assertj.core.api.Assertions.assertThat
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.mock.web.MockServletContext
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.web.servlet.HandlerMapping

class BugTrackRequestHttpServletRequestProcessorTest {
  private class Fixture {
    val scopes = mock<IScopes>()
    val logger = mock<ILogger>()

    fun getSut(
      request: HttpServletRequest,
      options: BugTrackOptions = BugTrackOptions(),
      provider: TransactionNameProvider = SpringMvcTransactionNameProvider(),
    ): BugTrackRequestHttpServletRequestProcessor {
      whenever(scopes.options).thenReturn(options)
      return BugTrackRequestHttpServletRequestProcessor(provider, request, logger)
    }
  }

  private val fixture = Fixture()

  @Test
  fun `when event does not have transaction name, sets the transaction name from the current request`() {
    val request =
      MockMvcRequestBuilders.get(URI.create("http://example.com?param1=xyz"))
        .requestAttr(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/some-path")
        .buildRequest(MockServletContext())
    val eventProcessor = fixture.getSut(request)
    val event = BugTrackEvent()

    eventProcessor.process(event, Hint())

    assertNotNull(event.transaction)
    assertEquals("GET /some-path", event.transaction)
  }

  @Test
  fun `provider failure uses safe transaction name`() {
    val failure = RuntimeException("provider failed")
    val request = mock<HttpServletRequest>()
    val eventProcessor =
      fixture.getSut(request, provider = TransactionNameProvider { throw failure })
    val event = BugTrackEvent()

    eventProcessor.process(event, Hint())

    assertThat(event.transaction).isEqualTo(DEFAULT_TRANSACTION_NAME)
  }

  @Test
  fun `fatal provider failure propagates`() {
    val failure = OutOfMemoryError("fatal")
    val request = mock<HttpServletRequest>()
    val eventProcessor =
      fixture.getSut(request, provider = TransactionNameProvider { throw failure })

    assertThat(assertFailsWith<OutOfMemoryError> { eventProcessor.process(BugTrackEvent(), Hint()) })
      .isSameAs(failure)
  }

  @Test
  fun `when event has transaction name set, does not overwrite transaction name with value from the current request`() {
    val request =
      MockMvcRequestBuilders.get(URI.create("http://example.com?param1=xyz"))
        .requestAttr(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/some-path")
        .buildRequest(MockServletContext())
    val eventProcessor = fixture.getSut(request)
    val event = BugTrackEvent()
    event.transaction = "some-transaction"

    eventProcessor.process(event, Hint())

    assertNotNull(event.transaction)
    assertEquals("some-transaction", event.transaction)
  }
}
