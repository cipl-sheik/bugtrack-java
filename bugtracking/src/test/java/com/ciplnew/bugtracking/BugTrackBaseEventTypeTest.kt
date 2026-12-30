package com.ciplnew.bugtracking

import kotlin.test.Test
import kotlin.test.assertEquals

class BugTrackBaseEventTypeTest {
  @Test
  fun `Session enum type has a session type string`() {
    assertEquals("session", BugTrackItemType.Session.itemType)
  }

  @Test
  fun `Event enum type has a event type string`() {
    assertEquals("event", BugTrackItemType.Event.itemType)
  }
}
