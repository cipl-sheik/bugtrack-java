package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.BugTrackUUID
import com.ciplnew.bugtracking.util.StringUtils
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.times

class BugTrackIdTest {
  @Test
  fun `does not throw when instantiated with corrupted UUID`() {
    val id = BugTrackId("0000-0000")
    assertEquals("00000000000000000000000000000000", id.toString())
  }

  @Test
  fun `dashes are stripped if initialized with 36char uuid string`() {
    val uuidString = UUID.randomUUID().toString()
    val id = BugTrackId(uuidString)
    assertEquals(uuidString.replace("-", ""), id.toString())
  }

  @Test
  fun `UUID is not generated on initialization`() {
    val uuid = BugTrackUUID.generateBugTrackId()
    Mockito.mockStatic(BugTrackUUID::class.java).use { utils ->
      utils.`when`<String> { BugTrackUUID.generateBugTrackId() }.thenReturn(uuid)
      val ignored = BugTrackId()
      utils.verify({ BugTrackUUID.generateBugTrackId() }, never())
    }
  }

  @Test
  fun `UUID is generated only once`() {
    val uuid = BugTrackUUID.generateBugTrackId()
    Mockito.mockStatic(BugTrackUUID::class.java).use { utils ->
      utils.`when`<String> { BugTrackUUID.generateBugTrackId() }.thenReturn(uuid)
      val bugtrackingId = BugTrackId()
      val uuid1 = bugtrackingId.toString()
      val uuid2 = bugtrackingId.toString()

      assertEquals(uuid1, uuid2)
      utils.verify({ BugTrackUUID.generateBugTrackId() }, times(1))
    }
  }

  @Test
  fun `normalizeUUID is never called when using empty constructor`() {
    Mockito.mockStatic(StringUtils::class.java).use { utils ->
      utils
        .`when`<Any> { StringUtils.normalizeUUID(any()) }
        .thenReturn("00000000000000000000000000000000")
      val bugtrackingId = BugTrackId()
      val uuid1 = bugtrackingId.toString()
      val uuid2 = bugtrackingId.toString()

      assertEquals(uuid1, uuid2)
      utils.verify({ StringUtils.normalizeUUID(any()) }, times(0))
    }
  }

  @Test
  fun `normalizeUUID is only called once when String is passed to constructor`() {
    Mockito.mockStatic(StringUtils::class.java).use { utils ->
      utils
        .`when`<Any> { StringUtils.normalizeUUID(any()) }
        .thenReturn("00000000000000000000000000000000")
      val bugtrackingId = BugTrackId("00000000000000000000000000000000")
      val uuid1 = bugtrackingId.toString()
      val uuid2 = bugtrackingId.toString()

      assertEquals(uuid1, uuid2)
      utils.verify({ StringUtils.normalizeUUID(any()) }, times(1))
    }
  }

  @Test
  fun `normalizeUUID is only called once when UUID is passed to constructor`() {
    Mockito.mockStatic(StringUtils::class.java).use { utils ->
      utils
        .`when`<Any> { StringUtils.normalizeUUID(any()) }
        .thenReturn("00000000000000000000000000000000")
      val bugtrackingId = BugTrackId(UUID.randomUUID())
      val uuid1 = bugtrackingId.toString()
      val uuid2 = bugtrackingId.toString()

      assertEquals(uuid1, uuid2)
      utils.verify({ StringUtils.normalizeUUID(any()) }, times(1))
    }
  }
}
