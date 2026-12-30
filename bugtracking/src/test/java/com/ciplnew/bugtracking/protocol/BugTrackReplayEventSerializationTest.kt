package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.DateUtils
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.BugTrackReplayEvent
import com.ciplnew.bugtracking.protocol.SerializationUtils.deserializeJson
import com.ciplnew.bugtracking.protocol.SerializationUtils.sanitizedFile
import com.ciplnew.bugtracking.protocol.SerializationUtils.serializeToString
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackReplayEventSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      BugTrackReplayEvent().apply {
        replayId = BugTrackId("f715e1d64ef64ea3ad7744b5230813c3")
        segmentId = 0
        timestamp = DateUtils.getDateTime("1942-07-09T12:55:34.000Z")
        replayStartTimestamp = DateUtils.getDateTime("1942-07-09T12:55:34.000Z")
        urls = listOf("ScreenOne")
        errorIds = listOf("ab3a347a4cc14fd4b4cf1dc56b670c5b")
        traceIds = listOf("340cfef948204549ac07c3b353c81c50")
        segmentNames = listOf("CheckoutActivity")
        BugTrackBaseEventSerializationTest.Fixture().update(this)
        // irrelevant for replay
        serverName = null
        breadcrumbs = null
        extras = null
      }
  }

  private val fixture = Fixture()

  @Before
  fun setup() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
  }

  @After
  fun teardown() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
  }

  @Test
  fun serialize() {
    val expected = sanitizedFile("json/bugtracking_replay_event.json")
    val actual = serializeToString(fixture.getSut(), fixture.logger)
    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/bugtracking_replay_event.json")
    val actual = deserializeJson(expectedJson, BugTrackReplayEvent.Deserializer(), fixture.logger)
    val actualJson = serializeToString(actual, fixture.logger)
    assertEquals(expectedJson, actualJson)
  }
}
