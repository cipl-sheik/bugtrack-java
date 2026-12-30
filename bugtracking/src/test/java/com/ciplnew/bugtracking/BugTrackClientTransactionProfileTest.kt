package com.ciplnew.bugtracking

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.clientreport.ClientReportTestHelper.Companion.assertClientReport
import com.ciplnew.bugtracking.clientreport.DiscardReason
import com.ciplnew.bugtracking.clientreport.DiscardedEvent
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import kotlin.test.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions
import org.mockito.kotlin.whenever

@RunWith(Parameterized::class)
class BugTrackClientTransactionProfileTest(
  private val callback: String,
  private val hasProfile: Boolean,
) {
  companion object {
    @JvmStatic
    @Parameterized.Parameters(name = "callback={0}, hasProfile={1}")
    fun data(): List<Array<Any>> =
      listOf("scope processor", "options processor", "beforeSendTransaction").flatMap { callback ->
        listOf(false, true).map { hasProfile -> arrayOf<Any>(callback, hasProfile) }
      }
  }

  @Test
  fun `transaction callback failure reports attached profile exactly once`() {
    val fixture = BugTrackClientTest.Fixture()
    val options = fixture.bugtrackingOptions
    options.eventProcessors.clear()
    val scope = Scope(options)
    val onDiscard = mock<BugTrackOptions.OnDiscardCallback>()
    options.onDiscard = onDiscard
    val failure = IllegalStateException("callback failed")
    if (callback == "beforeSendTransaction") {
      options.setBeforeSendTransaction { _, _ -> throw failure }
    } else {
      val processor = mock<EventProcessor>()
      whenever(processor.process(any<BugTrackTransaction>(), any())).thenThrow(failure)
      if (callback == "scope processor") {
        scope.addEventProcessor(processor)
      } else {
        options.addEventProcessor(processor)
      }
    }

    val id =
      fixture
        .getSut()
        .captureTransaction(
          BugTrackTransaction(fixture.bugtrackingTracer),
          fixture.bugtrackingTracer.traceContext(),
          scope,
          null,
          if (hasProfile) fixture.profilingTraceData else null,
        )

    assertThat(id).isEqualTo(BugTrackId.EMPTY_ID)
    verify(fixture.transport, never()).send(any(), anyOrNull())
    val expected =
      mutableListOf(
        DiscardedEvent(DiscardReason.CALLBACK_ERROR.reason, DataCategory.Transaction.category, 1),
        DiscardedEvent(DiscardReason.CALLBACK_ERROR.reason, DataCategory.Span.category, 2),
      )
    if (hasProfile) {
      expected.add(
        DiscardedEvent(DiscardReason.CALLBACK_ERROR.reason, DataCategory.Profile.category, 1),
      )
      verify(onDiscard).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Profile, 1)
    }
    assertClientReport(options.clientReportRecorder, expected)
    verify(onDiscard).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Transaction, 1)
    verify(onDiscard).execute(DiscardReason.CALLBACK_ERROR, DataCategory.Span, 2)
    verifyNoMoreInteractions(onDiscard)
  }

  @Test
  fun `intentional transaction drop reports attached profile exactly once`() {
    val fixture = BugTrackClientTest.Fixture()
    val options = fixture.bugtrackingOptions
    options.eventProcessors.clear()
    val scope = Scope(options)
    val onDiscard = mock<BugTrackOptions.OnDiscardCallback>()
    options.onDiscard = onDiscard
    val discardReason =
      if (callback == "beforeSendTransaction") {
        options.setBeforeSendTransaction { _, _ -> null }
        DiscardReason.BEFORE_SEND
      } else {
        val processor = mock<EventProcessor>()
        whenever(processor.process(any<BugTrackTransaction>(), any())).thenReturn(null)
        if (callback == "scope processor") {
          scope.addEventProcessor(processor)
        } else {
          options.addEventProcessor(processor)
        }
        DiscardReason.EVENT_PROCESSOR
      }

    val id =
      fixture
        .getSut()
        .captureTransaction(
          BugTrackTransaction(fixture.bugtrackingTracer),
          fixture.bugtrackingTracer.traceContext(),
          scope,
          null,
          if (hasProfile) fixture.profilingTraceData else null,
        )

    assertThat(id).isEqualTo(BugTrackId.EMPTY_ID)
    verify(fixture.transport, never()).send(any(), anyOrNull())
    val expected =
      mutableListOf(
        DiscardedEvent(discardReason.reason, DataCategory.Transaction.category, 1),
        DiscardedEvent(discardReason.reason, DataCategory.Span.category, 2),
      )
    if (hasProfile) {
      expected.add(DiscardedEvent(discardReason.reason, DataCategory.Profile.category, 1))
      verify(onDiscard).execute(discardReason, DataCategory.Profile, 1)
    }
    assertClientReport(options.clientReportRecorder, expected)
    verify(onDiscard).execute(discardReason, DataCategory.Transaction, 1)
    verify(onDiscard).execute(discardReason, DataCategory.Span, 2)
    verifyNoMoreInteractions(onDiscard)
  }
}
