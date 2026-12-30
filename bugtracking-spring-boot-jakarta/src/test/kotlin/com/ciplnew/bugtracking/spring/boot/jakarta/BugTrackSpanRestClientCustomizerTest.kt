package com.ciplnew.bugtracking.spring.boot.jakarta

import com.ciplnew.bugtracking.BaggageHeader
import com.ciplnew.bugtracking.Breadcrumb
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.Scope
import com.ciplnew.bugtracking.ScopeCallback
import com.ciplnew.bugtracking.ScopeType
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.BugTrackTraceHeader
import com.ciplnew.bugtracking.BugTrackTracer
import com.ciplnew.bugtracking.SpanStatus
import com.ciplnew.bugtracking.TracesSamplingDecision
import com.ciplnew.bugtracking.TransactionContext
import com.ciplnew.bugtracking.W3CTraceparentHeader
import com.ciplnew.bugtracking.mockServerRequestTimeoutMillis
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.apache.hc.client5.http.impl.classic.HttpClients
import org.assertj.core.api.Assertions.assertThat
import org.junit.Assert.assertNull
import org.mockito.Mockito.doAnswer
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.check
import org.mockito.kotlin.whenever
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory
import org.springframework.web.client.RestClient
import org.springframework.web.client.toEntity

class BugTrackSpanRestClientCustomizerTest {
  class Fixture {
    val bugtrackingOptions = BugTrackOptions()
    val scopes = mock<IScopes>()
    val restClientBuilder = RestClient.builder()
    var mockServer = MockWebServer()
    val transaction: BugTrackTracer
    internal val customizer = BugTrackSpanRestClientCustomizer(scopes)
    val url = mockServer.url("/test/123").toString()
    val scope = Scope(bugtrackingOptions)

    init {
      whenever(scopes.options).thenReturn(bugtrackingOptions)
      doAnswer { (it.arguments[0] as ScopeCallback).run(scope) }
        .whenever(scopes)
        .configureScope(any())
      doAnswer { (it.arguments[1] as ScopeCallback).run(scope) }
        .whenever(scopes)
        .configureScope(anyOrNull<ScopeType>(), any())
      transaction =
        BugTrackTracer(TransactionContext("aTransaction", "op", TracesSamplingDecision(true)), scopes)
    }

    fun getSut(
      isTransactionActive: Boolean,
      status: HttpStatus = HttpStatus.OK,
      socketPolicy: SocketPolicy = SocketPolicy.KEEP_OPEN,
      includeMockServerInTracingOrigins: Boolean = true,
    ): RestClient.Builder {
      customizer.customize(restClientBuilder)

      if (includeMockServerInTracingOrigins) {
        bugtrackingOptions.setTracePropagationTargets(listOf(mockServer.hostName))
      } else {
        bugtrackingOptions.setTracePropagationTargets(listOf("other-api"))
      }

      bugtrackingOptions.dsn = "https://key@bugtracking.io/proj"
      bugtrackingOptions.isTraceSampling = true

      mockServer.enqueue(
        MockResponse().setBody("OK").setSocketPolicy(socketPolicy).setResponseCode(status.value()),
      )

      if (isTransactionActive) {
        whenever(scopes.span).thenReturn(transaction)
      }

      return restClientBuilder.apply {
        val httpClient =
          HttpClients.custom()
            .disableAutomaticRetries() // Required to not make another request automatically
            .build()
        val requestFactory = HttpComponentsClientHttpRequestFactory(httpClient)
        requestFactory.setConnectTimeout(Duration.ofSeconds(2))
        requestFactory.setConnectionRequestTimeout(Duration.ofSeconds(2))
        it.requestFactory(requestFactory)
      }
    }
  }

  private val fixture = Fixture()

  @Test
  fun `when transaction is active, creates span around RestClient HTTP call`() {
    val result =
      fixture
        .getSut(isTransactionActive = true)
        .build()
        .get()
        .uri(fixture.url)
        .retrieve()
        .toEntity(String::class.java)

    assertThat(result.body).isEqualTo("OK")
    assertThat(fixture.transaction.spans).hasSize(1)
    val span = fixture.transaction.spans.first()
    assertThat(span.operation).isEqualTo("http.client")
    assertThat(span.description).isEqualTo("GET ${fixture.url}")
    assertThat(span.status).isEqualTo(SpanStatus.OK)

    val recordedRequest =
      fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertThat(recordedRequest.headers["bugtracking-trace"]!!)
      .startsWith(fixture.transaction.spanContext.traceId.toString())
      .endsWith("-1")
      .doesNotContain(fixture.transaction.spanContext.spanId.toString())
    assertThat(recordedRequest.headers["baggage"]!!)
      .contains(fixture.transaction.spanContext.traceId.toString())
  }

  @Test
  fun `when there is an active span, existing baggage headers are merged with bugtracking baggage into single header`() {
    val sut = fixture.getSut(isTransactionActive = true)
    val headers = HttpHeaders()
    headers.add("baggage", "thirdPartyBaggage=someValue")
    headers.add(
      "baggage",
      "secondThirdPartyBaggage=secondValue; property;propertyKey=propertyValue,anotherThirdPartyBaggage=anotherValue",
    )

    sut
      .build()
      .get()
      .uri(fixture.url)
      .httpRequest { it.headers.addAll(headers) }
      .retrieve()
      .toEntity(String::class.java)

    val recorderRequest =
      fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertNotNull(recorderRequest.headers[BugTrackTraceHeader.BUGTRACK_TRACE_HEADER])
    assertNotNull(recorderRequest.headers[BaggageHeader.BAGGAGE_HEADER])

    val baggageHeaderValues = recorderRequest.headers.values(BaggageHeader.BAGGAGE_HEADER)
    assertEquals(baggageHeaderValues.size, 1)
    assertTrue(
      baggageHeaderValues[0].startsWith(
        "thirdPartyBaggage=someValue,secondThirdPartyBaggage=secondValue; property;propertyKey=propertyValue,anotherThirdPartyBaggage=anotherValue",
      ),
    )
    assertTrue(baggageHeaderValues[0].contains("bugtracking-public_key=key"))
    assertTrue(baggageHeaderValues[0].contains("bugtracking-transaction=aTransaction"))
    assertTrue(baggageHeaderValues[0].contains("bugtracking-trace_id"))
  }

  @Test
  fun `when transaction is active and server is not listed in tracing origins, does not add bugtracking trace header to the request`() {
    fixture
      .getSut(isTransactionActive = true, includeMockServerInTracingOrigins = false)
      .build()
      .get()
      .uri(fixture.url)
      .retrieve()
      .toEntity(String::class.java)
    val recordedRequest =
      fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertThat(recordedRequest.headers[BugTrackTraceHeader.BUGTRACK_TRACE_HEADER]).isNull()
  }

  @Test
  fun `when transaction is active and server is listed in tracing origins, adds bugtracking trace header to the request`() {
    fixture
      .getSut(isTransactionActive = true, includeMockServerInTracingOrigins = true)
      .build()
      .get()
      .uri(fixture.url)
      .retrieve()
      .toEntity(String::class.java)
    val recordedRequest =
      fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertThat(recordedRequest.headers[BugTrackTraceHeader.BUGTRACK_TRACE_HEADER]).isNotNull()
  }

  @Test
  fun `when transaction is active and response code is not 2xx, creates span with error status around RestClient HTTP call`() {
    try {
      fixture
        .getSut(isTransactionActive = true, status = HttpStatus.INTERNAL_SERVER_ERROR)
        .build()
        .get()
        .uri(fixture.url)
        .retrieve()
        .toEntity(String::class.java)
    } catch (e: Throwable) {}
    assertThat(fixture.transaction.spans).hasSize(1)
    val span = fixture.transaction.spans.first()
    assertThat(span.operation).isEqualTo("http.client")
    assertThat(span.description).isEqualTo("GET ${fixture.url}")
    assertThat(span.status).isEqualTo(SpanStatus.INTERNAL_ERROR)
  }

  @Test
  fun `when transaction is active and throws IO exception, creates span with error status around RestClient HTTP call`() {
    try {
      val sut =
        fixture
          .getSut(isTransactionActive = true, socketPolicy = SocketPolicy.DISCONNECT_AT_START)
          .build()
      sut.get().uri(fixture.url).retrieve().toEntity(String::class.java)
    } catch (t: Throwable) {
      println(t)
    }
    fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertThat(fixture.transaction.spans).hasSize(1)
    val span = fixture.transaction.spans.first()
    assertThat(span.operation).isEqualTo("http.client")
    assertThat(span.description).isEqualTo("GET ${fixture.url}")
    assertThat(span.status).isEqualTo(SpanStatus.INTERNAL_ERROR)
  }

  @Test
  fun `when transaction is not active, does not create span around RestClient HTTP call`() {
    val result =
      fixture
        .getSut(isTransactionActive = false)
        .build()
        .get()
        .uri(fixture.url)
        .retrieve()
        .toEntity(String::class.java)

    assertThat(result.body).isEqualTo("OK")
    assertThat(fixture.transaction.spans).isEmpty()
  }

  @Test
  fun `when transaction is not active, adds tracing headers from scope`() {
    val sut = fixture.getSut(isTransactionActive = false)
    val headers = HttpHeaders()
    headers.add("baggage", "thirdPartyBaggage=someValue")
    headers.add(
      "baggage",
      "secondThirdPartyBaggage=secondValue; property;propertyKey=propertyValue,anotherThirdPartyBaggage=anotherValue",
    )

    sut
      .build()
      .get()
      .uri(fixture.url)
      .httpRequest { it.headers.addAll(headers) }
      .retrieve()
      .toEntity(String::class.java)

    val recorderRequest =
      fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertNotNull(recorderRequest.headers[BugTrackTraceHeader.BUGTRACK_TRACE_HEADER])
    assertNotNull(recorderRequest.headers[BaggageHeader.BAGGAGE_HEADER])

    val baggageHeaderValues = recorderRequest.headers.values(BaggageHeader.BAGGAGE_HEADER)
    assertEquals(baggageHeaderValues.size, 1)
    assertTrue(
      baggageHeaderValues[0].startsWith(
        "thirdPartyBaggage=someValue,secondThirdPartyBaggage=secondValue; property;propertyKey=propertyValue,anotherThirdPartyBaggage=anotherValue",
      ),
    )
    assertTrue(baggageHeaderValues[0].contains("bugtracking-public_key=key"))
    assertTrue(baggageHeaderValues[0].contains("bugtracking-trace_id"))
  }

  @Test
  fun `does not add bugtracking-trace header if span origin is ignored`() {
    fixture.bugtrackingOptions.setIgnoredSpanOrigins(listOf("auto.http.spring_jakarta.restclient"))
    val sut = fixture.getSut(isTransactionActive = false)
    val headers = HttpHeaders()

    sut
      .build()
      .get()
      .uri(fixture.url)
      .httpRequest { it.headers.addAll(headers) }
      .retrieve()
      .toEntity(String::class.java)

    val recorderRequest =
      fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertNull(recorderRequest.headers[BugTrackTraceHeader.BUGTRACK_TRACE_HEADER])
    assertNull(recorderRequest.headers[BaggageHeader.BAGGAGE_HEADER])
  }

  @Test
  fun `when transaction is active adds breadcrumb when http calls succeeds`() {
    fixture
      .getSut(isTransactionActive = true)
      .build()
      .post()
      .uri(fixture.url)
      .body("content")
      .retrieve()
      .toEntity(String::class.java)
    verify(fixture.scopes)
      .addBreadcrumb(
        check<Breadcrumb> {
          assertEquals("http", it.type)
          assertEquals(fixture.url, it.data["url"])
          assertEquals("POST", it.data["method"])
          assertEquals(7, it.data["request_body_size"])
        },
        anyOrNull(),
      )
  }

  @SuppressWarnings("SwallowedException")
  @Test
  fun `when transaction is active adds breadcrumb when http calls results in exception`() {
    try {
      fixture
        .getSut(isTransactionActive = true, status = HttpStatus.INTERNAL_SERVER_ERROR)
        .build()
        .get()
        .uri(fixture.url)
        .retrieve()
        .toEntity(String::class.java)
    } catch (e: Throwable) {}
    verify(fixture.scopes)
      .addBreadcrumb(
        check<Breadcrumb> {
          assertEquals("http", it.type)
          assertEquals(fixture.url, it.data["url"])
          assertEquals("GET", it.data["method"])
        },
        anyOrNull(),
      )
  }

  @Test
  fun `when transaction is not active adds breadcrumb when http calls succeeds`() {
    fixture
      .getSut(isTransactionActive = false)
      .build()
      .post()
      .uri(fixture.url)
      .body("content")
      .retrieve()
      .toEntity(String::class.java)
    verify(fixture.scopes)
      .addBreadcrumb(
        check<Breadcrumb> {
          assertEquals("http", it.type)
          assertEquals(fixture.url, it.data["url"])
          assertEquals("POST", it.data["method"])
          assertEquals(7, it.data["request_body_size"])
        },
        anyOrNull(),
      )
  }

  @SuppressWarnings("SwallowedException")
  @Test
  fun `when transaction is not active adds breadcrumb when http calls results in exception`() {
    try {
      fixture
        .getSut(isTransactionActive = false, status = HttpStatus.INTERNAL_SERVER_ERROR)
        .build()
        .get()
        .uri(fixture.url)
        .retrieve()
        .toEntity(String::class.java)
    } catch (e: Throwable) {}
    verify(fixture.scopes)
      .addBreadcrumb(
        check<Breadcrumb> {
          assertEquals("http", it.type)
          assertEquals(fixture.url, it.data["url"])
          assertEquals("GET", it.data["method"])
        },
        anyOrNull(),
      )
  }

  @Test
  fun `adds W3C traceparent header when propagateTraceparent is enabled`() {
    fixture.bugtrackingOptions.isPropagateTraceparent = true
    fixture
      .getSut(isTransactionActive = true, includeMockServerInTracingOrigins = true)
      .build()
      .get()
      .uri(fixture.url)
      .retrieve()
      .toEntity(String::class.java)
    val recordedRequest =
      fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertNotNull(recordedRequest.headers[BugTrackTraceHeader.BUGTRACK_TRACE_HEADER])
    assertNotNull(recordedRequest.headers[W3CTraceparentHeader.TRACEPARENT_HEADER])
  }

  @Test
  fun `does not add W3C traceparent header when propagateTraceparent is disabled`() {
    fixture.bugtrackingOptions.isPropagateTraceparent = false
    fixture
      .getSut(isTransactionActive = true, includeMockServerInTracingOrigins = true)
      .build()
      .get()
      .uri(fixture.url)
      .retrieve()
      .toEntity(String::class.java)
    val recordedRequest =
      fixture.mockServer.takeRequest(mockServerRequestTimeoutMillis, TimeUnit.MILLISECONDS)!!
    assertNotNull(recordedRequest.headers[BugTrackTraceHeader.BUGTRACK_TRACE_HEADER])
    assertNull(recordedRequest.headers[W3CTraceparentHeader.TRACEPARENT_HEADER])
  }
}
