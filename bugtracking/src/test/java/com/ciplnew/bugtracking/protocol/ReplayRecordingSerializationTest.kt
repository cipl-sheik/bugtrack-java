package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.FileFromResources
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.ReplayRecording
import com.ciplnew.bugtracking.protocol.SerializationUtils.deserializeJson
import com.ciplnew.bugtracking.protocol.SerializationUtils.serializeToString
import com.ciplnew.bugtracking.rrweb.RRWebBreadcrumbEventSerializationTest
import com.ciplnew.bugtracking.rrweb.RRWebInteractionEventSerializationTest
import com.ciplnew.bugtracking.rrweb.RRWebInteractionMoveEventSerializationTest
import com.ciplnew.bugtracking.rrweb.RRWebMetaEventSerializationTest
import com.ciplnew.bugtracking.rrweb.RRWebSpanEventSerializationTest
import com.ciplnew.bugtracking.rrweb.RRWebVideoEventSerializationTest
import kotlin.test.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class ReplayRecordingSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      ReplayRecording().apply {
        segmentId = 0
        payload =
          listOf(
            RRWebMetaEventSerializationTest.Fixture().getSut(),
            RRWebVideoEventSerializationTest.Fixture().getSut(),
            RRWebBreadcrumbEventSerializationTest.Fixture().getSut(),
            RRWebSpanEventSerializationTest.Fixture().getSut(),
            RRWebInteractionEventSerializationTest.Fixture().getSut(),
            RRWebInteractionMoveEventSerializationTest.Fixture().getSut(),
          )
      }
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    val expected = FileFromResources.invoke("json/replay_recording.json").substringBeforeLast("\n")
    val actual = serializeToString(fixture.getSut(), fixture.logger)
    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson =
      FileFromResources.invoke("json/replay_recording.json").substringBeforeLast("\n")
    val actual = deserializeJson(expectedJson, ReplayRecording.Deserializer(), fixture.logger)
    val actualJson = serializeToString(actual, fixture.logger)
    assertEquals(expectedJson, actualJson)
  }
}
