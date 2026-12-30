package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.BugTrackUUID
import com.ciplnew.bugtracking.SpanId
import kotlin.test.Test
import kotlin.test.assertEquals
import org.mockito.Mockito
import org.mockito.kotlin.never
import org.mockito.kotlin.times

class SpanIdTest {
  @Test
  fun `ID is not generated on initialization`() {
    val uuid = BugTrackUUID.generateSpanId()
    Mockito.mockStatic(BugTrackUUID::class.java).use { utils ->
      utils.`when`<String> { BugTrackUUID.generateSpanId() }.thenReturn(uuid)
      val ignored = SpanId()
      utils.verify({ BugTrackUUID.generateSpanId() }, never())
    }
  }

  @Test
  fun `ID is generated only once`() {
    val uuid = BugTrackUUID.generateSpanId()
    Mockito.mockStatic(BugTrackUUID::class.java).use { utils ->
      utils.`when`<String> { BugTrackUUID.generateSpanId() }.thenReturn(uuid)
      val spanId = SpanId()
      val uuid1 = spanId.toString()
      val uuid2 = spanId.toString()

      assertEquals(uuid1, uuid2)
      utils.verify({ BugTrackUUID.generateSpanId() }, times(1))
    }
  }
}
