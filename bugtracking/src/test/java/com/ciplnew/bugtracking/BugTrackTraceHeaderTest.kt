package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.exception.InvalidBugTrackTraceHeaderException
import com.ciplnew.bugtracking.protocol.BugTrackId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.text.substring

class BugTrackTraceHeaderTest {
  @Test
  fun `when bugtracking-trace header is incorrect throws exception`() {
    val bugtrackingId = BugTrackId()
    val ex = assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("$bugtrackingId") }
    assertEquals("bugtracking-trace header does not conform to expected format: $bugtrackingId", ex.message)
  }

  @Test
  fun `when there is a trailing dash without sampling decision throws exception`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val ex =
      assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("$bugtrackingId-$spanId-") }
    assertEquals(
      "bugtracking-trace header does not conform to expected format: $bugtrackingId-$spanId-",
      ex.message,
    )
  }

  @Test
  fun `when trace-id has less than 32 characters throws exception`() {
    val bugtrackingId = BugTrackId().toString().substring(0, 8)
    val spanId = SpanId()
    val ex =
      assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("$bugtrackingId-$spanId") }
    assertEquals(
      "bugtracking-trace header does not conform to expected format: $bugtrackingId-$spanId",
      ex.message,
    )
  }

  @Test
  fun `when trace-id has more than 32 characters throws exception`() {
    val bugtrackingId = BugTrackId().toString() + "abc"
    val spanId = SpanId()
    val ex =
      assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("$bugtrackingId-$spanId") }
    assertEquals(
      "bugtracking-trace header does not conform to expected format: $bugtrackingId-$spanId",
      ex.message,
    )
  }

  @Test
  fun `when trace-id contains invalid characters throws exception`() {
    var bugtrackingId = BugTrackId().toString()
    bugtrackingId = bugtrackingId.substring(0, 8) + "g" + bugtrackingId.substring(8)
    val spanId = SpanId()
    val ex =
      assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("$bugtrackingId-$spanId") }
    assertEquals(
      "bugtracking-trace header does not conform to expected format: $bugtrackingId-$spanId",
      ex.message,
    )
  }

  @Test
  fun `when span-id has less than 16 characters throws exception`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId().toString().substring(0, 8)
    val ex =
      assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("$bugtrackingId-$spanId") }
    assertEquals(
      "bugtracking-trace header does not conform to expected format: $bugtrackingId-$spanId",
      ex.message,
    )
  }

  @Test
  fun `when span-id has more than 32 characters throws exception`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId().toString() + "abc"
    val ex =
      assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("$bugtrackingId-$spanId") }
    assertEquals(
      "bugtracking-trace header does not conform to expected format: $bugtrackingId-$spanId",
      ex.message,
    )
  }

  @Test
  fun `when span-id contains invalid characters throws exception`() {
    val bugtrackingId = BugTrackId()
    var spanId = SpanId().toString()
    spanId = spanId.substring(0, 8) + "g" + spanId.substring(8)
    val ex =
      assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("$bugtrackingId-$spanId") }
    assertEquals(
      "bugtracking-trace header does not conform to expected format: $bugtrackingId-$spanId",
      ex.message,
    )
  }

  @Test
  fun `handles header with positive sampling decision`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val header = BugTrackTraceHeader("$bugtrackingId-$spanId-1")
    assertEquals(bugtrackingId, header.traceId)
    assertEquals(spanId, header.spanId)
    assertEquals(true, header.isSampled)
  }

  @Test
  fun `handles header with negative sampling decision`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val header = BugTrackTraceHeader("$bugtrackingId-$spanId-0")
    assertEquals(bugtrackingId, header.traceId)
    assertEquals(spanId, header.spanId)
    assertEquals(false, header.isSampled)
  }

  @Test
  fun `handles header without sampling decision`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val header = BugTrackTraceHeader("$bugtrackingId-$spanId")
    assertEquals(bugtrackingId, header.traceId)
    assertEquals(spanId, header.spanId)
    assertNull(header.isSampled)
  }

  @Test
  fun `handles header without sampling decision and leading whitespace`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val header = BugTrackTraceHeader(" \t $bugtrackingId-$spanId")
    assertEquals(bugtrackingId, header.traceId)
    assertEquals(spanId, header.spanId)
    assertNull(header.isSampled)
  }

  @Test
  fun `handles header without sampling decision and trailing whitespace`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val header = BugTrackTraceHeader("$bugtrackingId-$spanId \t ")
    assertEquals(bugtrackingId, header.traceId)
    assertEquals(spanId, header.spanId)
    assertNull(header.isSampled)
  }

  @Test
  fun `when sampling decision is not made, getValue returns header with traceId and spanId`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val header = BugTrackTraceHeader("$bugtrackingId-$spanId")
    assertEquals("$bugtrackingId-$spanId", header.value)
  }

  @Test
  fun `when sampling decision positive, getValue returns header with traceId and spanId and sampling`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val header = BugTrackTraceHeader("$bugtrackingId-$spanId-1")
    assertEquals("$bugtrackingId-$spanId-1", header.value)
  }

  @Test
  fun `when sampling decision negative, getValue returns header with traceId and spanId and sampling`() {
    val bugtrackingId = BugTrackId()
    val spanId = SpanId()
    val header = BugTrackTraceHeader("$bugtrackingId-$spanId-0")
    assertEquals("$bugtrackingId-$spanId-0", header.value)
  }

  @Test
  fun `throws InvalidBugTrackTraceHeaderException when traceId has invalid value`() {
    assertFailsWith<InvalidBugTrackTraceHeaderException> { BugTrackTraceHeader("xxx-${SpanId()}-0") }
  }
}
