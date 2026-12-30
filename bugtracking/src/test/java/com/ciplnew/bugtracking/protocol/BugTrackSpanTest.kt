package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.BugTrackLongDate
import com.ciplnew.bugtracking.BugTrackTracer
import com.ciplnew.bugtracking.Span
import com.ciplnew.bugtracking.SpanOptions
import com.ciplnew.bugtracking.TransactionContext
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackSpanTest {
  @Test
  fun `end timestamps is kept null if not provided`() {
    // when a span with a start timestamp is generated
    val span =
      Span(
        TransactionContext("name", "op"),
        mock<BugTrackTracer>(),
        mock<IScopes>(),
        SpanOptions().also { it.startTimestamp = BugTrackLongDate(1000000) },
      )

    val bugtrackingSpan = BugTrackSpan(span)

    // then the start timestamp should be correctly set
    assertEquals(0.001, bugtrackingSpan.startTimestamp)

    // but the end time should remain untouched
    assertNull(bugtrackingSpan.timestamp)
  }
}
