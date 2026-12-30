package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.BugTrackLockReason
import kotlin.test.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackLockReasonSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      BugTrackLockReason().apply {
        address = "0x0d3a2f0a"
        type = BugTrackLockReason.BLOCKED
        threadId = 11
        className = "Object"
        packageName = "java.lang"
      }
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    val expected = SerializationUtils.sanitizedFile("json/bugtracking_lock_reason.json")
    val actual = SerializationUtils.serializeToString(fixture.getSut(), fixture.logger)

    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson = SerializationUtils.sanitizedFile("json/bugtracking_lock_reason.json")
    val actual =
      SerializationUtils.deserializeJson<BugTrackLockReason>(
        expectedJson,
        BugTrackLockReason.Deserializer(),
        fixture.logger,
      )
    val actualJson = SerializationUtils.serializeToString(actual, fixture.logger)

    assertEquals(expectedJson, actualJson)
  }
}
