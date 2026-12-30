package com.ciplnew.bugtracking.transport

import com.ciplnew.bugtracking.CachedEvent
import com.ciplnew.bugtracking.Hint
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.BugTrackEnvelopeHeader
import com.ciplnew.bugtracking.BugTrackEnvelopeItem
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackNanotimeDate
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.BugTrackOptionsManipulator
import com.ciplnew.bugtracking.Session
import com.ciplnew.bugtracking.clientreport.NoOpClientReportRecorder
import com.ciplnew.bugtracking.dsnString
import com.ciplnew.bugtracking.hints.DiskFlushNotification
import com.ciplnew.bugtracking.hints.Enqueable
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.protocol.User
import com.ciplnew.bugtracking.test.injectForField
import com.ciplnew.bugtracking.util.HintUtils
import java.io.IOException
import java.util.Date
import java.util.concurrent.RejectedExecutionHandler
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.check
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class AsyncHttpTransportTest {
  private class Fixture {
    var connection = mock<HttpConnection>()
    var transportGate = mock<ITransportGate>()
    var executor = mock<QueuedThreadPoolExecutor>()
    var rateLimiter = mock<RateLimiter>()
    var bugtrackingOptions: BugTrackOptions =
      BugTrackOptions().apply {
        dsn = dsnString
        setSerializer(mock())
        setEnvelopeDiskCache(mock())
      }
    var clientReportRecorder = NoOpClientReportRecorder()

    init {
      // this is an executor service running immediately in the current thread. Of course this
      // defeats the
      // purpose of the AsyncConnection but enables us to easily test the behavior of the send jobs
      // that
      // AsyncConnection creates and submits to the executor.
      whenever(executor.submit(any())).thenAnswer {
        (it.arguments[0] as Runnable).run()
        null
      }
    }

    fun getSUT(): AsyncHttpTransport {
      BugTrackOptionsManipulator.setClientReportRecorder(bugtrackingOptions, clientReportRecorder)
      return AsyncHttpTransport(executor, bugtrackingOptions, rateLimiter, transportGate, connection)
    }
  }

  private val fixture = Fixture()

  @Test
  fun `successful send discards the envelope from cache`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }
    whenever(fixture.connection.send(any())).thenReturn(TransportResult.success())

    // when
    fixture.getSUT().send(envelope)

    // then
    val order = inOrder(fixture.connection, fixture.bugtrackingOptions.envelopeDiskCache)

    // because storeBeforeSend is enabled by default
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).storeEnvelope(eq(envelope), anyOrNull())

    order.verify(fixture.connection).send(eq(envelope))
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).discard(eq(envelope))
  }

  @Test
  fun `stores envelope in cache if sending is not allowed`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(false)
    whenever(fixture.rateLimiter.filter(eq(envelope), anyOrNull())).thenReturn(envelope)

    // when
    fixture.getSUT().send(envelope)

    // then
    verify(fixture.bugtrackingOptions.envelopeDiskCache).storeEnvelope(eq(envelope), anyOrNull())
    verify(fixture.rateLimiter).filter(eq(envelope), anyOrNull())
  }

  @Test
  fun `discards envelope after unsuccessful send 500`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(eq(envelope), anyOrNull())).thenReturn(envelope)
    whenever(fixture.connection.send(any())).thenReturn(TransportResult.error(500))

    // when
    try {
      fixture.getSUT().send(envelope)
    } catch (e: IllegalStateException) {
      // expected - this is how the AsyncConnection signals failure to the executor for it to retry
    }

    // then
    val order = inOrder(fixture.connection, fixture.bugtrackingOptions.envelopeDiskCache)

    // because storeBeforeSend is enabled by default
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).storeEnvelope(eq(envelope), anyOrNull())

    order.verify(fixture.connection).send(eq(envelope))
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).discard(eq(envelope))
  }

  @Test
  fun `discards envelope after unsuccessful send 400`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(eq(envelope), anyOrNull())).thenReturn(envelope)
    whenever(fixture.connection.send(any())).thenReturn(TransportResult.error(400))

    // when
    try {
      fixture.getSUT().send(envelope)
    } catch (e: IllegalStateException) {
      // expected - this is how the AsyncConnection signals failure to the executor for it to retry
    }

    // then
    val order = inOrder(fixture.connection, fixture.bugtrackingOptions.envelopeDiskCache)

    // because storeBeforeSend is enabled by default
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).storeEnvelope(eq(envelope), anyOrNull())

    order.verify(fixture.connection).send(eq(envelope))
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).discard(eq(envelope))
  }

  @Test
  fun `discards envelope after unsuccessful send 413`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(eq(envelope), anyOrNull())).thenReturn(envelope)
    whenever(fixture.connection.send(any())).thenReturn(TransportResult.error(413))

    // when
    try {
      fixture.getSUT().send(envelope)
    } catch (e: IllegalStateException) {
      // expected - this is how the AsyncConnection signals failure to the executor for it to retry
    }

    // then
    val order = inOrder(fixture.connection, fixture.bugtrackingOptions.envelopeDiskCache)

    // because storeBeforeSend is enabled by default
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).storeEnvelope(eq(envelope), anyOrNull())

    order.verify(fixture.connection).send(eq(envelope))
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).discard(eq(envelope))
  }

  @Test
  fun `discards envelope after unsuccessful send 429`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(eq(envelope), anyOrNull())).thenReturn(envelope)
    whenever(fixture.bugtrackingOptions.envelopeDiskCache.storeEnvelope(any(), anyOrNull()))
      .thenReturn(true)
    whenever(fixture.connection.send(any())).thenReturn(TransportResult.error(429))

    // when
    try {
      fixture.getSUT().send(envelope)
    } catch (e: IllegalStateException) {
      // expected - this is how the AsyncConnection signals failure to the executor for it to retry
    }

    // then
    val order = inOrder(fixture.connection, fixture.bugtrackingOptions.envelopeDiskCache)

    // because storeBeforeSend is enabled by default
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).storeEnvelope(eq(envelope), anyOrNull())

    order.verify(fixture.connection).send(eq(envelope))
    order.verify(fixture.bugtrackingOptions.envelopeDiskCache).discard(eq(envelope))
  }

  @Test
  fun `stores envelope after send failure`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(eq(envelope), anyOrNull())).thenReturn(envelope)
    whenever(fixture.connection.send(any())).thenThrow(IOException())

    // when
    try {
      fixture.getSUT().send(envelope)
    } catch (e: IllegalStateException) {
      // expected - this is how the AsyncConnection signals failure to the executor for it to retry
    }

    // then
    val order = inOrder(fixture.connection, fixture.bugtrackingOptions.envelopeDiskCache)
    order.verify(fixture.connection).send(eq(envelope))
    verify(fixture.bugtrackingOptions.envelopeDiskCache, never()).discard(any())
  }

  @Test
  fun `when event is filtered out, do not submit runnable`() {
    // given
    val ev = BugTrackEvent()
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenReturn(null)
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, ev, null)

    // when
    fixture.getSUT().send(envelope)

    // then
    verify(fixture.executor, never()).submit(any())
  }

  @Test
  fun `when event is not filtered out, submit runnable`() {
    // given
    val ev = BugTrackEvent()
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, ev, null)

    // when
    fixture.getSUT().send(envelope)

    // then
    verify(fixture.executor).submit(any())
  }

  @Test
  fun `when session is filtered out, do not submit runnable`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenReturn(null)

    // when
    fixture.getSUT().send(envelope)

    // then
    verify(fixture.executor, never()).submit(any())
  }

  @Test
  fun `when session is filtered out, discard session`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenReturn(null)

    // when
    val hints = HintUtils.createWithTypeCheckHint(CachedEvent())
    fixture.getSUT().send(envelope, hints)

    // then
    verify(fixture.bugtrackingOptions.envelopeDiskCache).discard(any())
  }

  @Test
  fun `when session is filtered out, do nothing`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenReturn(null)

    // when
    fixture.getSUT().send(envelope)

    // then
    verify(fixture.bugtrackingOptions.envelopeDiskCache, never()).discard(any())
  }

  @Test
  fun `when session is not filtered out, submit runnable`() {
    // given
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }

    // when
    fixture.getSUT().send(envelope)

    // then
    verify(fixture.executor).submit(any())
  }

  @Test
  fun `When envelopes have retry after items, ignore them and send others`() {
    val sessionItem =
      BugTrackEnvelopeItem.fromSession(fixture.bugtrackingOptions.serializer, createSession())
    val eventItem = BugTrackEnvelopeItem.fromEvent(fixture.bugtrackingOptions.serializer, BugTrackEvent())
    val envelope = BugTrackEnvelope(BugTrackEnvelopeHeader(), arrayListOf(sessionItem, eventItem))

    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer {
      BugTrackEnvelope(BugTrackEnvelopeHeader(), arrayListOf(eventItem))
    }
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.connection.send(any<BugTrackEnvelope>())).thenReturn(TransportResult.success())
    fixture.getSUT().send(envelope)
    verify(fixture.connection).send(check { assertEquals(1, it.items.count()) })
  }

  @Test
  fun `when event is filtered out and cached, discard session`() {
    // given
    val ev = BugTrackEvent()
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenReturn(null)
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, ev, null)

    // when
    val hints = HintUtils.createWithTypeCheckHint(CachedEvent())
    fixture.getSUT().send(envelope, hints)

    // then
    verify(fixture.bugtrackingOptions.envelopeDiskCache).discard(any())
  }

  @Test
  fun `when event is filtered out but not cached, do nothing`() {
    // given
    val ev = BugTrackEvent()
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenReturn(null)
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, ev, null)

    // when
    fixture.getSUT().send(envelope)

    // then
    verify(fixture.bugtrackingOptions.envelopeDiskCache, never()).discard(any())
  }

  @Test
  fun `flush waits for executor to finish tasks`() {
    val sut = fixture.getSUT()
    sut.flush(500)
    verify(fixture.executor).waitTillIdle(500)
  }

  @Test
  fun `sets current date to sent_at in envelope header before send`() {
    // given
    val now = Date(9001)
    fixture.bugtrackingOptions.dateProvider = mock()
    whenever(fixture.bugtrackingOptions.dateProvider.now()).thenReturn(BugTrackNanotimeDate(now.time, 0))

    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }
    whenever(fixture.connection.send(any())).thenReturn(TransportResult.success())

    // when
    val sut = fixture.getSUT()
    sut.send(envelope)

    // then
    verify(fixture.connection).send(check { assertEquals(it.header.sentAt, now) })
  }

  @Test
  fun `sets current date to sent_at in envelope header before send when sent with hint`() {
    // given
    val now = Date(9001)
    fixture.bugtrackingOptions.dateProvider = mock()
    whenever(fixture.bugtrackingOptions.dateProvider.now()).thenReturn(BugTrackNanotimeDate(now.time, 0))

    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }
    whenever(fixture.connection.send(any())).thenReturn(TransportResult.success())

    // when
    val sut = fixture.getSUT()
    sut.send(envelope, Hint())

    // then
    verify(fixture.connection).send(check { assertEquals(it.header.sentAt, now) })
  }

  @Test
  fun `close closes the rate limiter`() {
    val sut = fixture.getSUT()
    sut.close()

    verify(fixture.rateLimiter).close()
  }

  @Test
  fun `close uses flushTimeoutMillis option to schedule termination`() {
    fixture.bugtrackingOptions.flushTimeoutMillis = 123
    val sut = fixture.getSUT()
    sut.close()

    verify(fixture.executor).awaitTermination(eq(123), eq(TimeUnit.MILLISECONDS))
  }

  @Test
  fun `close with isRestarting false uses flushTimeoutMillis option to schedule termination`() {
    fixture.bugtrackingOptions.flushTimeoutMillis = 123
    val sut = fixture.getSUT()
    sut.close(false)

    verify(fixture.executor).awaitTermination(eq(123), eq(TimeUnit.MILLISECONDS))
  }

  @Test
  fun `close shuts down the executor and runs executing runnable through rejectedExecutionHandler`() {
    val rejectedExecutionHandler = mock<RejectedExecutionHandler>()
    val sut = fixture.getSUT()
    val runnable = mock<Runnable>()

    // Emulate a runnable currently being executed
    sut.injectForField("currentRunnable", runnable)
    whenever(fixture.executor.rejectedExecutionHandler).thenReturn(rejectedExecutionHandler)
    sut.close(false)

    verify(fixture.executor).shutdownNow()
    verify(rejectedExecutionHandler).rejectedExecution(eq(runnable), eq(fixture.executor))
  }

  @Test
  fun `does not shut down executor immediately on restart`() {
    val rejectedExecutionHandler = mock<RejectedExecutionHandler>()
    val sut = fixture.getSUT()
    val runnable = mock<Runnable>()

    // Emulate a runnable currently being executed
    sut.injectForField("currentRunnable", runnable)
    whenever(fixture.executor.rejectedExecutionHandler).thenReturn(rejectedExecutionHandler)
    sut.close(true)

    verify(fixture.executor).shutdown()
    verify(fixture.executor, never()).shutdownNow()
    verify(rejectedExecutionHandler, never()).rejectedExecution(eq(runnable), eq(fixture.executor))
  }

  @Test
  fun `when DiskFlushNotification is not flushable, does not flush`() {
    // given
    val ev = BugTrackEvent()
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, ev, null)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }

    var calledFlush = false
    val bugtrackingHint =
      object : DiskFlushNotification {
        override fun markFlushed() {
          calledFlush = true
        }

        override fun isFlushable(eventId: BugTrackId?): Boolean = false

        override fun setFlushable(eventId: BugTrackId) = Unit
      }
    val hint = HintUtils.createWithTypeCheckHint(bugtrackingHint)

    // when
    fixture.getSUT().send(envelope, hint)

    // then
    assertFalse(calledFlush)
  }

  @Test
  fun `when DiskFlushNotification is flushable, marks it as flushed`() {
    // given
    val ev = BugTrackEvent()
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, ev, null)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }

    var calledFlush = false
    val bugtrackingHint =
      object : DiskFlushNotification {
        override fun markFlushed() {
          calledFlush = true
        }

        override fun isFlushable(eventId: BugTrackId?): Boolean = envelope.header.eventId == eventId

        override fun setFlushable(eventId: BugTrackId) = Unit
      }
    val hint = HintUtils.createWithTypeCheckHint(bugtrackingHint)

    // when
    fixture.getSUT().send(envelope, hint)

    // then
    assertTrue(calledFlush)
  }

  @Test
  fun `when event is Enqueable, marks it after sending to the queue`() {
    val envelope = BugTrackEnvelope.from(fixture.bugtrackingOptions.serializer, createSession(), null)
    whenever(fixture.transportGate.isConnected).thenReturn(true)
    whenever(fixture.rateLimiter.filter(any(), anyOrNull())).thenAnswer { it.arguments[0] }
    whenever(fixture.connection.send(any())).thenReturn(TransportResult.success())

    var called = false
    val hint =
      HintUtils.createWithTypeCheckHint(
        object : Enqueable {
          override fun markEnqueued() {
            called = true
          }
        },
      )
    fixture.getSUT().send(envelope, hint)

    assertTrue(called)
  }

  @Test
  fun `is healthy if not rate limited and not rejected recently`() {
    whenever(fixture.rateLimiter.isAnyRateLimitActive()).thenReturn(false)
    whenever(fixture.executor.didRejectRecently()).thenReturn(false)

    assertTrue(fixture.getSUT().isHealthy)
  }

  @Test
  fun `is unhealthy if rate limited and not rejected recently`() {
    whenever(fixture.rateLimiter.isAnyRateLimitActive()).thenReturn(true)
    whenever(fixture.executor.didRejectRecently()).thenReturn(false)

    assertFalse(fixture.getSUT().isHealthy)
  }

  @Test
  fun `is unhealthy if not rate limited but rejected recently`() {
    whenever(fixture.rateLimiter.isAnyRateLimitActive()).thenReturn(false)
    whenever(fixture.executor.didRejectRecently()).thenReturn(true)

    assertFalse(fixture.getSUT().isHealthy)
  }

  @Test
  fun `is unhealthy if rate limited and rejected recently`() {
    whenever(fixture.rateLimiter.isAnyRateLimitActive()).thenReturn(true)
    whenever(fixture.executor.didRejectRecently()).thenReturn(true)

    assertFalse(fixture.getSUT().isHealthy)
  }

  private fun createSession(): Session = Session("123", User(), "env", "release")
}
