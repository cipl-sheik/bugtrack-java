package com.ciplnew.bugtracking.logger

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.DataCategory
import com.ciplnew.bugtracking.IBugTrackClient
import com.ciplnew.bugtracking.IBugTrackExecutorService
import com.ciplnew.bugtracking.BugTrackLogEvent
import com.ciplnew.bugtracking.BugTrackLogEvents
import com.ciplnew.bugtracking.BugTrackLogLevel
import com.ciplnew.bugtracking.BugTrackNanotimeDate
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.clientreport.ClientReportTestHelper
import com.ciplnew.bugtracking.clientreport.DiscardReason
import com.ciplnew.bugtracking.clientreport.DiscardedEvent
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.test.DeferredExecutorService
import com.ciplnew.bugtracking.test.injectForField
import com.ciplnew.bugtracking.util.JsonSerializationUtils
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeast
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

class LoggerBatchProcessorTest {
  @Test
  fun `flush without accepted items does not submit processor work`() {
    val mockExecutor = mock<IBugTrackExecutorService>()
    val processor = LoggerBatchProcessor(BugTrackOptions(), mock(), mockExecutor)

    processor.flush(0)

    verifyNoInteractions(mockExecutor)
  }

  @Test
  fun `close without accepted items does not submit processor work`() {
    for (isRestarting in listOf(false, true)) {
      val mockExecutor = mock<IBugTrackExecutorService>()
      val processor = LoggerBatchProcessor(BugTrackOptions(), mock(), mockExecutor)

      processor.close(isRestarting)

      verify(mockExecutor).close(any())
      verify(mockExecutor, never()).schedule(any(), any())
      verify(mockExecutor, never()).submit(any<Runnable>())
    }
  }

  @Test
  fun `schedules another flush after previous flush has run`() {
    val mockClient = mock<IBugTrackClient>()
    val mockExecutor = DeferredExecutorService()
    val processor = LoggerBatchProcessor(BugTrackOptions(), mockClient, mockExecutor)

    processor.add(BugTrackLogEvent(BugTrackId(), BugTrackNanotimeDate(), "first", BugTrackLogLevel.INFO))
    mockExecutor.runAll()

    processor.add(BugTrackLogEvent(BugTrackId(), BugTrackNanotimeDate(), "second", BugTrackLogLevel.INFO))
    assertThat(mockExecutor.hasScheduledRunnables()).isTrue()
    mockExecutor.runAll()

    val captor = argumentCaptor<BugTrackLogEvents>()
    verify(mockClient, times(2)).captureBatchedLogEvents(captor.capture())
    assertThat(captor.allValues.flatMap { it.items }.map { it.body })
      .containsExactly("first", "second")
      .inOrder()
  }

  @Test
  fun `drops log events after reaching MAX_QUEUE_SIZE limit`() {
    // given
    val mockClient = mock<IBugTrackClient>()
    val mockExecutor = DeferredExecutorService()
    val options = BugTrackOptions()
    val processor = LoggerBatchProcessor(options, mockClient)
    processor.injectForField("executorService", mockExecutor)

    for (i in 1..1001) {
      val logEvent =
        BugTrackLogEvent(BugTrackId(), BugTrackNanotimeDate(), "log message $i", BugTrackLogLevel.INFO)
      processor.add(logEvent)
    }

    // run twice since a non full batch would be scheduled at the end
    mockExecutor.runAll()
    mockExecutor.runAll()

    // assert that the transport received 1000 log events
    val captor = argumentCaptor<BugTrackLogEvents>()
    verify(mockClient, atLeast(1)).captureBatchedLogEvents(captor.capture())

    val allCapturedEvents = mutableListOf<BugTrackLogEvent>()
    captor.allValues.forEach { logEvents -> allCapturedEvents.addAll(logEvents.items) }

    assertEquals(1000, allCapturedEvents.size)

    // assert that log 1001 did not make it but log 1000 did get sent
    val log1000Found = allCapturedEvents.any { it.body == "log message 1000" }
    val log1001Found = allCapturedEvents.any { it.body == "log message 1001" }

    assertTrue(log1000Found, "Log 1000 should have been sent")
    assertFalse(log1001Found, "Log 1001 should not have been sent")
  }

  @Test
  fun `records client report when log event is dropped due to queue overflow`() {
    // given
    val mockClient = mock<IBugTrackClient>()
    val mockExecutor = DeferredExecutorService()
    val options = BugTrackOptions()
    val processor = LoggerBatchProcessor(options, mockClient)
    processor.injectForField("executorService", mockExecutor)

    // fill the queue to MAX_QUEUE_SIZE
    for (i in 1..1000) {
      val logEvent =
        BugTrackLogEvent(BugTrackId(), BugTrackNanotimeDate(), "log message $i", BugTrackLogLevel.INFO)
      processor.add(logEvent)
    }

    // add one more log event that should be dropped
    val droppedLogEvent =
      BugTrackLogEvent(BugTrackId(), BugTrackNanotimeDate(), "dropped log", BugTrackLogLevel.INFO)
    processor.add(droppedLogEvent)

    // calculate expected bytes for the dropped log event
    val expectedBytes =
      JsonSerializationUtils.byteSizeOf(options.serializer, options.logger, droppedLogEvent)

    // verify that a client report was recorded for the dropped log item and bytes
    val expectedEvents =
      mutableListOf(
        DiscardedEvent(DiscardReason.QUEUE_OVERFLOW.reason, DataCategory.LogItem.category, 1),
        DiscardedEvent(
          DiscardReason.QUEUE_OVERFLOW.reason,
          DataCategory.LogByte.category,
          expectedBytes,
        ),
      )

    ClientReportTestHelper.assertClientReport(options.clientReportRecorder, expectedEvents)
  }
}
