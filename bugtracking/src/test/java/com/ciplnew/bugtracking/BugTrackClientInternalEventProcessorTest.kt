package com.ciplnew.bugtracking

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.clientreport.ClientReportTestHelper.Companion.assertClientReport
import com.ciplnew.bugtracking.clientreport.DiscardReason
import com.ciplnew.bugtracking.clientreport.DiscardedEvent
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor
import com.ciplnew.bugtracking.protocol.Feedback
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import kotlin.test.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.check
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.same
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@RunWith(Parameterized::class)
class BugTrackClientInternalEventProcessorTest(private val onScope: Boolean) {
  companion object {
    @JvmStatic
    @Parameterized.Parameters(name = "onScope={0}")
    fun data(): List<Array<Boolean>> = listOf(arrayOf(false), arrayOf(true))
  }

  private val fixture = BugTrackClientTest.Fixture()
  private val options = fixture.bugtrackingOptions
  private val scope = Scope(options)
  private val processor = mock<BugTrackEventProcessor>()
  private val nextProcessor = mock<EventProcessor>()
  private val onDiscard = mock<BugTrackOptions.OnDiscardCallback>()
  private val logger = mock<ILogger>()
  private val failure = IllegalStateException("SDK processor failed")

  init {
    options.eventProcessors.clear()
    options.onDiscard = onDiscard
    options.setLogger(logger)
    options.logs.isEnabled = true
    options.metrics.isEnabled = true
    if (onScope) {
      scope.addEventProcessor(processor)
      scope.addEventProcessor(nextProcessor)
    } else {
      options.addEventProcessor(processor)
      options.addEventProcessor(nextProcessor)
    }
  }

  @Test
  fun `SDK event processor failure keeps event and runs remaining callbacks`() {
    val event = BugTrackEvent()
    val beforeSend = mock<BugTrackOptions.BeforeSendCallback>()
    whenever(processor.process(any<BugTrackEvent>(), any())).thenThrow(failure)
    whenever(nextProcessor.process(any<BugTrackEvent>(), any())).thenAnswer { it.arguments[0] }
    whenever(beforeSend.execute(any(), any())).thenAnswer { it.arguments[0] }
    options.beforeSend = beforeSend

    val id = fixture.getSut().captureEvent(event, scope)

    assertThat(id).isEqualTo(event.eventId)
    verify(nextProcessor).process(same(event), any())
    verify(beforeSend).execute(same(event), any())
    verify(fixture.transport)
      .send(check { assertThat(it.header.eventId).isEqualTo(id) }, anyOrNull())
    assertFailureLoggedWithoutLoss("event")
  }

  @Test
  fun `SDK transaction processor failure keeps transaction and spans`() {
    val transaction = BugTrackTransaction(fixture.bugtrackingTracer)
    val beforeSend = mock<BugTrackOptions.BeforeSendTransactionCallback>()
    whenever(processor.process(any<BugTrackTransaction>(), any())).thenThrow(failure)
    whenever(nextProcessor.process(any<BugTrackTransaction>(), any())).thenAnswer { it.arguments[0] }
    whenever(beforeSend.execute(any(), any())).thenAnswer { it.arguments[0] }
    options.beforeSendTransaction = beforeSend

    val id = fixture.getSut().captureTransaction(transaction, scope, null)

    assertThat(id).isEqualTo(transaction.eventId)
    verify(nextProcessor).process(same(transaction), any())
    verify(beforeSend).execute(same(transaction), any())
    verify(fixture.transport)
      .send(
        check {
          val sent = it.items.first().getTransaction(options.serializer)!!
          assertThat(sent.eventId).isEqualTo(id)
          assertThat(sent.spans).hasSize(1)
        },
        anyOrNull(),
      )
    assertFailureLoggedWithoutLoss("transaction")
  }

  @Test
  fun `SDK transaction processor failure keeps attached profile without reporting loss`() {
    val transaction = BugTrackTransaction(fixture.bugtrackingTracer)
    whenever(processor.process(any<BugTrackTransaction>(), any())).thenThrow(failure)
    whenever(nextProcessor.process(any<BugTrackTransaction>(), any())).thenAnswer { it.arguments[0] }

    val id =
      fixture
        .getSut()
        .captureTransaction(
          transaction,
          fixture.bugtrackingTracer.traceContext(),
          scope,
          null,
          fixture.profilingTraceData,
        )

    assertThat(id).isEqualTo(transaction.eventId)
    verify(fixture.transport)
      .send(
        check {
          assertThat(it.items.map { item -> item.header.type })
            .containsExactly(BugTrackItemType.Transaction, BugTrackItemType.Profile)
        },
        anyOrNull(),
      )
    assertFailureLoggedWithoutLoss("transaction")
  }

  @Test
  fun `SDK feedback processor failure keeps feedback and runs remaining callbacks`() {
    val feedback = Feedback("message")
    val beforeSend = mock<BugTrackOptions.BeforeSendCallback>()
    whenever(processor.process(any<BugTrackEvent>(), any())).thenThrow(failure)
    whenever(nextProcessor.process(any<BugTrackEvent>(), any())).thenAnswer { it.arguments[0] }
    whenever(beforeSend.execute(any(), any())).thenAnswer { it.arguments[0] }
    options.beforeSendFeedback = beforeSend

    val id = fixture.getSut().captureFeedback(feedback, null, scope)

    assertThat(id).isNotEqualTo(BugTrackId.EMPTY_ID)
    verify(nextProcessor)
      .process(
        check<BugTrackEvent> {
          assertThat(it.contexts.feedback).isSameInstanceAs(feedback)
        },
        any(),
      )
    verify(beforeSend).execute(check { assertThat(it.eventId).isEqualTo(id) }, any())
    verify(fixture.transport)
      .send(check { assertThat(it.header.eventId).isEqualTo(id) }, anyOrNull())
    assertFailureLoggedWithoutLoss("feedback event")
  }

  @Test
  fun `SDK log processor failure keeps log and runs remaining callbacks`() {
    val event = BugTrackLogEvent(BugTrackId(), BugTrackNanotimeDate(), "message", BugTrackLogLevel.WARN)
    val beforeSend = mock<BugTrackOptions.Logs.BeforeSendLogCallback>()
    whenever(processor.process(any<BugTrackLogEvent>())).thenThrow(failure)
    whenever(nextProcessor.process(any<BugTrackLogEvent>())).thenAnswer { it.arguments[0] }
    whenever(beforeSend.execute(any())).thenAnswer { it.arguments[0] }
    options.logs.beforeSend = beforeSend

    fixture.getSut().captureLog(event, scope)

    verify(nextProcessor).process(same(event))
    verify(beforeSend).execute(same(event))
    verify(fixture.loggerBatchProcessor).add(same(event))
    assertFailureLoggedWithoutLoss("log event")
  }

  @Test
  fun `SDK metric processor failure keeps metric and runs remaining callbacks`() {
    val event = BugTrackMetricsEvent(BugTrackId(), BugTrackNanotimeDate(), "name", "gauge", 123.0)
    val beforeSend = mock<BugTrackOptions.Metrics.BeforeSendMetricCallback>()
    whenever(processor.process(any<BugTrackMetricsEvent>(), any())).thenThrow(failure)
    whenever(nextProcessor.process(any<BugTrackMetricsEvent>(), any())).thenAnswer { it.arguments[0] }
    whenever(beforeSend.execute(any(), any())).thenAnswer { it.arguments[0] }
    options.metrics.beforeSend = beforeSend

    fixture.getSut().captureMetric(event, scope, null)

    verify(nextProcessor).process(same(event), any())
    verify(beforeSend).execute(same(event), any())
    verify(fixture.metricsBatchProcessor).add(same(event))
    assertFailureLoggedWithoutLoss("metrics event")
  }

  @Test
  fun `SDK processor returning null still drops event as event_processor`() {
    whenever(processor.process(any<BugTrackEvent>(), any())).thenReturn(null)

    val id = fixture.getSut().captureEvent(BugTrackEvent(), scope)

    assertThat(id).isEqualTo(BugTrackId.EMPTY_ID)
    verify(nextProcessor, never()).process(any<BugTrackEvent>(), any())
    verify(fixture.transport, never()).send(any(), anyOrNull())
    assertClientReport(
      options.clientReportRecorder,
      listOf(DiscardedEvent(DiscardReason.EVENT_PROCESSOR.reason, DataCategory.Error.category, 1)),
    )
  }

  @Test
  fun `customer processor failure after SDK processor failure still drops event`() {
    whenever(processor.process(any<BugTrackEvent>(), any())).thenThrow(failure)
    whenever(nextProcessor.process(any<BugTrackEvent>(), any()))
      .thenThrow(IllegalArgumentException("customer"))
    val beforeSend = mock<BugTrackOptions.BeforeSendCallback>()
    options.beforeSend = beforeSend

    val id = fixture.getSut().captureEvent(BugTrackEvent(), scope)

    assertThat(id).isEqualTo(BugTrackId.EMPTY_ID)
    verify(nextProcessor).process(any<BugTrackEvent>(), any())
    verifyNoInteractions(beforeSend)
    verify(fixture.transport, never()).send(any(), anyOrNull())
    assertClientReport(
      options.clientReportRecorder,
      listOf(DiscardedEvent(DiscardReason.CALLBACK_ERROR.reason, DataCategory.Error.category, 1)),
    )
    verify(onDiscard).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Error, 1)
  }

  @Test
  fun `spans removed before SDK processor failure retain event_processor accounting`() {
    val transaction = BugTrackTransaction(fixture.bugtrackingTracer)
    whenever(processor.process(any<BugTrackTransaction>(), any())).doAnswer {
      transaction.spans.clear()
      throw failure
    }
    whenever(nextProcessor.process(any<BugTrackTransaction>(), any())).thenAnswer { it.arguments[0] }

    val id = fixture.getSut().captureTransaction(transaction, scope, null)

    assertThat(id).isEqualTo(transaction.eventId)
    verify(nextProcessor).process(same(transaction), any())
    verify(fixture.transport).send(any(), anyOrNull())
    assertClientReport(
      options.clientReportRecorder,
      listOf(DiscardedEvent(DiscardReason.EVENT_PROCESSOR.reason, DataCategory.Span.category, 1)),
    )
  }

  private fun assertFailureLoggedWithoutLoss(item: String) {
    verify(logger)
      .log(
        eq(BugTrackLevel.ERROR),
        same(failure),
        eq("An exception occurred while processing $item by processor: %s"),
        eq(processor.javaClass.name),
      )
    assertClientReport(options.clientReportRecorder, emptyList())
    verifyNoInteractions(onDiscard)
  }
}
