package com.ciplnew.bugtracking.internal.eventprocessor

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.EventProcessor
import com.ciplnew.bugtracking.BugTrackOptions
import kotlin.test.Test

class BugTrackEventProcessorTest {
  @Test
  fun `default SDK event processors are marked as BugTrack processors`() {
    assertThat(BugTrackOptions().eventProcessors).isNotEmpty()
    assertThat(BugTrackOptions().eventProcessors.all { it is BugTrackEventProcessor }).isTrue()
  }

  @Test
  fun `customer event processors are not marked as BugTrack processors`() {
    val processor = object : EventProcessor {}

    assertThat(processor).isNotInstanceOf(BugTrackEventProcessor::class.java)
  }
}
