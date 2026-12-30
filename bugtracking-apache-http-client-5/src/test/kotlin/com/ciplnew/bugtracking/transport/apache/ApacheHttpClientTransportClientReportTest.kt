package com.ciplnew.bugtracking.transport.apache

import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.RequestDetails
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.BugTrackOptionsManipulator
import com.ciplnew.bugtracking.clientreport.DiscardReason
import com.ciplnew.bugtracking.clientreport.IClientReportRecorder
import com.ciplnew.bugtracking.hints.Retryable
import com.ciplnew.bugtracking.transport.RateLimiter
import com.ciplnew.bugtracking.transport.ReusableCountLatch
import com.ciplnew.bugtracking.util.HintUtils
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import org.apache.hc.client5.http.async.methods.SimpleHttpResponse
import org.apache.hc.client5.http.impl.async.CloseableHttpAsyncClient
import org.apache.hc.core5.concurrent.FutureCallback
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.same
import org.mockito.kotlin.spy
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever

class ApacheHttpClientTransportClientReportTest {
  class Fixture {
    val options: BugTrackOptions
    val logger = mock<ILogger>()
    val rateLimiter = mock<RateLimiter>()
    val clientReportRecorder = mock<IClientReportRecorder>()
    val requestDetails =
      RequestDetails("http://key@localhost/proj", mapOf("header-name" to "header-value"))
    val client = mock<CloseableHttpAsyncClient>()
    val currentlyRunning = spy<ReusableCountLatch>()
    val executorService = Executors.newFixedThreadPool(2)
    val envelopeBeforeClientReportAttached: BugTrackEnvelope
    val envelopeAfterClientReportAttached: BugTrackEnvelope

    init {
      whenever(rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }
      options = BugTrackOptions()
      options.setSerializer(mock())
      options.setDiagnosticLevel(BugTrackLevel.WARNING)
      options.setDebug(true)
      options.setLogger(logger)
      BugTrackOptionsManipulator.setClientReportRecorder(options, clientReportRecorder)

      envelopeBeforeClientReportAttached =
        BugTrackEnvelope.from(options.serializer, BugTrackEvent(), null)
      envelopeAfterClientReportAttached =
        BugTrackEnvelope.from(options.serializer, BugTrackEvent(), null)
      whenever(
          clientReportRecorder.attachReportToEnvelope(same(envelopeBeforeClientReportAttached)),
        )
        .thenReturn(envelopeAfterClientReportAttached)
    }

    fun getSut(
      response: SimpleHttpResponse? = null,
      queueFull: Boolean = false,
    ): ApacheHttpClientTransport {
      val transport =
        ApacheHttpClientTransport(options, requestDetails, client, rateLimiter, currentlyRunning)

      if (response != null) {
        whenever(client.execute(any(), any())).thenAnswer {
          (it.arguments[1] as FutureCallback<SimpleHttpResponse>).completed(response)
          CompletableFuture.completedFuture(response)
        }
      }

      if (queueFull) {
        whenever(currentlyRunning.count).thenReturn(options.maxQueueSize)
      }
      return transport
    }
  }

  private val fixture = Fixture()

  @AfterTest
  fun `shutdown executor`() {
    fixture.executorService.shutdownNow()
  }

  @Test
  fun `attaches client report to envelope`() {
    val sut = fixture.getSut(SimpleHttpResponse(200))

    sut.send(fixture.envelopeBeforeClientReportAttached)

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, never()).recordLostEnvelope(any(), any())
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `records lost envelope when queue is full for non retryable`() {
    val sut = fixture.getSut(queueFull = true)

    sut.send(fixture.envelopeBeforeClientReportAttached)

    verify(fixture.clientReportRecorder, never()).attachReportToEnvelope(any())
    verify(fixture.clientReportRecorder, times(1))
      .recordLostEnvelope(
        eq(DiscardReason.QUEUE_OVERFLOW),
        eq(fixture.envelopeBeforeClientReportAttached),
      )
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `records lost envelope when queue is full for retryable`() {
    val sut = fixture.getSut(queueFull = true)

    sut.send(fixture.envelopeBeforeClientReportAttached, retryableHint())

    verify(fixture.clientReportRecorder, never()).attachReportToEnvelope(any())
    verify(fixture.clientReportRecorder, times(1))
      .recordLostEnvelope(
        eq(DiscardReason.QUEUE_OVERFLOW),
        same(fixture.envelopeBeforeClientReportAttached),
      )
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `records lost envelope on 500 error for non retryable`() {
    val sut = fixture.getSut(SimpleHttpResponse(500))

    sut.send(fixture.envelopeBeforeClientReportAttached)

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, times(1))
      .recordLostEnvelope(
        eq(DiscardReason.SEND_ERROR),
        same(fixture.envelopeAfterClientReportAttached),
      )
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `does not record lost envelope on 500 error for retryable`() {
    val sut = fixture.getSut(SimpleHttpResponse(500))

    sut.send(fixture.envelopeBeforeClientReportAttached, retryableHint())

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, never()).recordLostEnvelope(any(), any())
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `records lost envelope on 400 error for non retryable`() {
    val sut = fixture.getSut(SimpleHttpResponse(400))

    sut.send(fixture.envelopeBeforeClientReportAttached)

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, times(1))
      .recordLostEnvelope(
        eq(DiscardReason.SEND_ERROR),
        same(fixture.envelopeAfterClientReportAttached),
      )
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `does not record lost envelope on 400 error for retryable`() {
    val sut = fixture.getSut(SimpleHttpResponse(400))

    sut.send(fixture.envelopeBeforeClientReportAttached, retryableHint())

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, never()).recordLostEnvelope(any(), any())
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `records lost envelope with send_error on 413 for non retryable`() {
    val sut = fixture.getSut(SimpleHttpResponse(413))

    sut.send(fixture.envelopeBeforeClientReportAttached)

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, times(1))
      .recordLostEnvelope(
        eq(DiscardReason.SEND_ERROR),
        same(fixture.envelopeAfterClientReportAttached),
      )
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `does not record lost envelope on 413 error for retryable`() {
    val sut = fixture.getSut(SimpleHttpResponse(413))

    sut.send(fixture.envelopeBeforeClientReportAttached, retryableHint())

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, never()).recordLostEnvelope(any(), any())
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `does not record lost envelope on 429 error for non retryable`() {
    val sut = fixture.getSut(SimpleHttpResponse(429))

    sut.send(fixture.envelopeBeforeClientReportAttached)

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, never()).recordLostEnvelope(any(), any())
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `does not record lost envelope on 429 error for retryable`() {
    val sut = fixture.getSut(SimpleHttpResponse(429))

    sut.send(fixture.envelopeBeforeClientReportAttached, retryableHint())

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, never()).recordLostEnvelope(any(), any())
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `does not record lost envelope on io exception for retryable`() {
    val sut = fixture.getSut()
    whenever(fixture.client.execute(any(), any())).thenThrow(RuntimeException("thrown on purpose"))

    sut.send(fixture.envelopeBeforeClientReportAttached, retryableHint())

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, never()).recordLostEnvelope(any(), any())
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  @Test
  fun `records lost envelope on io exception for non retryable`() {
    val sut = fixture.getSut()
    whenever(fixture.client.execute(any(), any())).thenThrow(RuntimeException("thrown on purpose"))

    sut.send(fixture.envelopeBeforeClientReportAttached)

    verify(fixture.clientReportRecorder, times(1))
      .attachReportToEnvelope(same(fixture.envelopeBeforeClientReportAttached))
    verify(fixture.clientReportRecorder, times(1))
      .recordLostEnvelope(
        eq(DiscardReason.NETWORK_ERROR),
        same(fixture.envelopeAfterClientReportAttached),
      )
    verifyNoMoreInteractions(fixture.clientReportRecorder)
  }

  private fun retryableHint() = HintUtils.createWithTypeCheckHint(TestRetryable())
}

class TestRetryable : Retryable {
  private var retry = false

  override fun setRetry(retry: Boolean) {
    this.retry = retry
  }

  override fun isRetry(): Boolean = this.retry
}
