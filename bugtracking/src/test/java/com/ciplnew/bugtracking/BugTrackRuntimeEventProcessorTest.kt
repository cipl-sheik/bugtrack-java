package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.protocol.BugTrackRuntime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BugTrackRuntimeEventProcessorTest {
  private val eventProcessor = BugTrackRuntimeEventProcessor("16", "OpenJDK")

  @Test
  fun `when event does not have a runtime, sets runtime`() {
    val event = eventProcessor.process(BugTrackEvent(), null)
    assertNotNull(event) {
      assertNotNull(it.contexts.runtime) { runtime ->
        assertEquals("OpenJDK", runtime.name)
        assertEquals("16", runtime.version)
      }
    }
  }

  @Test
  fun `when event has runtime with null name and null version, sets runtime`() {
    val event = BugTrackEvent()
    event.contexts.setRuntime(BugTrackRuntime())
    val result = eventProcessor.process(event, null)
    assertNotNull(result) {
      assertNotNull(it.contexts.runtime) { runtime ->
        assertEquals("OpenJDK", runtime.name)
        assertEquals("16", runtime.version)
      }
    }
  }

  @Test
  fun `when event has runtime with null name and version set, does not change runtime`() {
    val event = BugTrackEvent()
    val runtime = BugTrackRuntime()
    runtime.version = "1.1"
    event.contexts.setRuntime(runtime)
    val result = eventProcessor.process(event, null)
    assertNotNull(result) {
      assertNotNull(it.contexts.runtime) { runtime ->
        assertNull(runtime.name)
        assertEquals("1.1", runtime.version)
      }
    }
  }

  @Test
  fun `when event has runtime with null version and name set, does not change runtime`() {
    val event = BugTrackEvent()
    val runtime = BugTrackRuntime()
    runtime.name = "Java"
    event.contexts.setRuntime(runtime)
    val result = eventProcessor.process(event, null)
    assertNotNull(result) {
      assertNotNull(it.contexts.runtime) { runtime ->
        assertNull(runtime.version)
        assertEquals("Java", runtime.name)
      }
    }
  }
}
