package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.util.UUIDStringUtils
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class UUIDStringUtilsTest {
  @Test
  fun `UUID toString matches UUIDStringUtils to String`() {
    val uuid = UUID.randomUUID()
    val bugtrackingIdString = uuid.toString().replace("-", "")
    assertEquals(bugtrackingIdString, UUIDStringUtils.toBugTrackIdString(uuid))
  }

  @Test
  fun `UUID toString matches UUIDStringUtils to String for SpanId`() {
    val uuid = UUID.randomUUID()
    val bugtrackingIdString = uuid.toString().replace("-", "").substring(0, 16)
    assertEquals(bugtrackingIdString, UUIDStringUtils.toBugTrackSpanIdString(uuid))
  }
}
