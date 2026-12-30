package com.ciplnew.bugtracking.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame

class BugTrackRuntimeTest {
  @Test
  fun `copying BugTrack runtime wont have the same references`() {
    val runtime = BugTrackRuntime()
    val unknown = mapOf(Pair("unknown", "unknown"))
    runtime.setUnknown(unknown)

    val clone = BugTrackRuntime(runtime)

    assertNotNull(clone)
    assertNotSame(runtime, clone)

    assertNotSame(runtime.unknown, clone.unknown)
  }

  @Test
  fun `copying BugTrack runtime system will have the same values`() {
    val runtime = BugTrackRuntime()
    runtime.name = "name"
    runtime.version = "version"
    runtime.rawDescription = "raw description"
    val unknown = mapOf(Pair("unknown", "unknown"))
    runtime.setUnknown(unknown)

    val clone = BugTrackRuntime(runtime)

    assertEquals("name", clone.name)
    assertEquals("version", clone.version)
    assertEquals("raw description", clone.rawDescription)
    assertNotNull(clone.unknown) { assertEquals("unknown", it["unknown"]) }
  }
}
