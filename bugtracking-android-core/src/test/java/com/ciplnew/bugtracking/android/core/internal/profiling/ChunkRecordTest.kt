package com.ciplnew.bugtracking.android.core.internal.profiling

import com.ciplnew.bugtracking.BugTrackLongDate
import com.ciplnew.bugtracking.profiling.ProfileRecordingState
import com.ciplnew.bugtracking.protocol.BugTrackId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChunkRecordTest {
  private val chunkStart = BugTrackLongDate(1000)
  private val chunkEnd = BugTrackLongDate(2000)

  private fun getSut(withEnd: Boolean = true): ChunkRecord =
    ChunkRecord(BugTrackId(), chunkStart).apply { if (withEnd) setEndTimestamp(chunkEnd) }

  @Test
  fun `a new chunk has an unknown state`() {
    assertEquals(ProfileRecordingState.UNKNOWN, getSut().recordingState)
  }

  @Test
  fun `not recorded is final`() {
    val chunk = getSut()

    chunk.recordingState = ProfileRecordingState.NOT_RECORDED
    chunk.recordingState = ProfileRecordingState.RECORDED

    assertEquals(ProfileRecordingState.NOT_RECORDED, chunk.recordingState)
  }

  @Test
  fun `a recorded chunk can still turn out to be not recorded`() {
    val chunk = getSut()

    chunk.recordingState = ProfileRecordingState.RECORDED
    chunk.recordingState = ProfileRecordingState.NOT_RECORDED

    assertEquals(ProfileRecordingState.NOT_RECORDED, chunk.recordingState)
  }

  @Test
  fun `a chunk has only ended once it has an end timestamp`() {
    assertFalse(getSut(withEnd = false).hasEnded())
    assertTrue(getSut().hasEnded())
  }

  @Test
  fun `a window inside the chunk overlaps`() {
    assertTrue(getSut().overlaps(BugTrackLongDate(1200), BugTrackLongDate(1800)))
  }

  @Test
  fun `a window around the chunk overlaps`() {
    assertTrue(getSut().overlaps(BugTrackLongDate(500), BugTrackLongDate(2500)))
  }

  @Test
  fun `a window ending exactly at the chunk start overlaps`() {
    assertTrue(getSut().overlaps(BugTrackLongDate(500), chunkStart))
  }

  @Test
  fun `a window starting exactly at the chunk end overlaps`() {
    assertTrue(getSut().overlaps(chunkEnd, BugTrackLongDate(2500)))
  }

  @Test
  fun `a window before the chunk does not overlap`() {
    assertFalse(getSut().overlaps(BugTrackLongDate(500), BugTrackLongDate(999)))
  }

  @Test
  fun `a window after the chunk does not overlap`() {
    assertFalse(getSut().overlaps(BugTrackLongDate(2001), BugTrackLongDate(2500)))
  }

  @Test
  fun `a running chunk covers everything from its start on`() {
    val chunk = getSut(withEnd = false)

    assertTrue(chunk.overlaps(BugTrackLongDate(1200), BugTrackLongDate(1200)))
    assertTrue(chunk.overlaps(BugTrackLongDate(9000), BugTrackLongDate(9000)))
    assertFalse(chunk.overlaps(BugTrackLongDate(500), BugTrackLongDate(999)))
  }
}
