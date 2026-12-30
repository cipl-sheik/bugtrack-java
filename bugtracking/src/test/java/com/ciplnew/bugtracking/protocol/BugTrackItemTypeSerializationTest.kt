package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.JsonObjectReader
import com.ciplnew.bugtracking.JsonObjectWriter
import com.ciplnew.bugtracking.BugTrackItemType
import java.io.StringReader
import java.io.StringWriter
import kotlin.test.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackItemTypeSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    assertEquals(serialize(BugTrackItemType.Session), json("session"))
    assertEquals(serialize(BugTrackItemType.Event), json("event"))
    assertEquals(serialize(BugTrackItemType.UserFeedback), json("user_report"))
    assertEquals(serialize(BugTrackItemType.Attachment), json("attachment"))
    assertEquals(serialize(BugTrackItemType.Transaction), json("transaction"))
    assertEquals(serialize(BugTrackItemType.Profile), json("profile"))
    assertEquals(serialize(BugTrackItemType.ProfileChunk), json("profile_chunk"))
    assertEquals(serialize(BugTrackItemType.ClientReport), json("client_report"))
    assertEquals(serialize(BugTrackItemType.ReplayEvent), json("replay_event"))
    assertEquals(serialize(BugTrackItemType.ReplayRecording), json("replay_recording"))
    assertEquals(serialize(BugTrackItemType.ReplayVideo), json("replay_video"))
    assertEquals(serialize(BugTrackItemType.CheckIn), json("check_in"))
    assertEquals(serialize(BugTrackItemType.Feedback), json("feedback"))
    assertEquals(serialize(BugTrackItemType.Span), json("span"))
    assertEquals(serialize(BugTrackItemType.TraceMetric), json("trace_metric"))
  }

  @Test
  fun deserialize() {
    assertEquals(deserialize(json("session")), BugTrackItemType.Session)
    assertEquals(deserialize(json("event")), BugTrackItemType.Event)
    assertEquals(deserialize(json("user_report")), BugTrackItemType.UserFeedback)
    assertEquals(deserialize(json("attachment")), BugTrackItemType.Attachment)
    assertEquals(deserialize(json("transaction")), BugTrackItemType.Transaction)
    assertEquals(deserialize(json("profile")), BugTrackItemType.Profile)
    assertEquals(deserialize(json("profile_chunk")), BugTrackItemType.ProfileChunk)
    assertEquals(deserialize(json("client_report")), BugTrackItemType.ClientReport)
    assertEquals(deserialize(json("replay_event")), BugTrackItemType.ReplayEvent)
    assertEquals(deserialize(json("replay_recording")), BugTrackItemType.ReplayRecording)
    assertEquals(deserialize(json("replay_video")), BugTrackItemType.ReplayVideo)
    assertEquals(deserialize(json("check_in")), BugTrackItemType.CheckIn)
    assertEquals(deserialize(json("feedback")), BugTrackItemType.Feedback)
    assertEquals(deserialize(json("span")), BugTrackItemType.Span)
    assertEquals(deserialize(json("trace_metric")), BugTrackItemType.TraceMetric)
  }

  private fun json(type: String): String = "{\"type\":\"${type}\"}"

  private fun serialize(src: BugTrackItemType): String {
    val wrt = StringWriter()
    val jsonWrt = JsonObjectWriter(wrt, 100)
    jsonWrt.beginObject()
    jsonWrt.name("type")
    src.serialize(jsonWrt, fixture.logger)
    jsonWrt.endObject()
    return wrt.toString()
  }

  private fun deserialize(json: String): BugTrackItemType {
    val reader = JsonObjectReader(StringReader(json))
    reader.beginObject()
    reader.nextName()
    return BugTrackItemType.Deserializer().deserialize(reader, fixture.logger)
  }
}
