package com.ciplnew.bugtracking

import junit.framework.TestCase.assertEquals
import kotlin.test.Test

class BugTrackUUIDTest {
  @Test
  fun `generated BugTrackID is 32 characters long`() {
    val bugtrackingId = BugTrackUUID.generateBugTrackId()
    assertEquals(32, bugtrackingId.length)
  }

  @Test
  fun `generated SpanID is 16 characters long`() {
    val bugtrackingId = BugTrackUUID.generateSpanId()
    assertEquals(16, bugtrackingId.length)
  }
}
