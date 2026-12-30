package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.DateUtils
import com.ciplnew.bugtracking.FileFromResources
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.JsonObjectReader
import com.ciplnew.bugtracking.JsonObjectWriter
import com.ciplnew.bugtracking.JsonSerializable
import com.ciplnew.bugtracking.BugTrackAttributeType
import com.ciplnew.bugtracking.BugTrackLogEvent
import com.ciplnew.bugtracking.BugTrackLogEventAttributeValue
import com.ciplnew.bugtracking.BugTrackLogEvents
import com.ciplnew.bugtracking.BugTrackLogLevel
import com.ciplnew.bugtracking.SpanId
import java.io.StringReader
import java.io.StringWriter
import kotlin.test.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackLogsSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      BugTrackLogEvents(
        listOf(
          BugTrackLogEvent(
              BugTrackId("5c1f73d39486827b9e60ceb1fc23277a"),
              DateUtils.dateToSeconds(DateUtils.getDateTime("2004-04-10T18:24:03.000Z")),
              "42e6bd2a-c45e-414d-8066-ed5196fbc686",
              BugTrackLogLevel.INFO,
            )
            .also {
              it.spanId = SpanId("0a53026963414893")
              it.attributes =
                mutableMapOf(
                  "bugtracking.sdk.name" to
                    BugTrackLogEventAttributeValue("string", "bugtracking.java.spring-boot.jakarta"),
                  "bugtracking.environment" to BugTrackLogEventAttributeValue("string", "production"),
                  "custom.array" to BugTrackLogEventAttributeValue("array", listOf("a", "b")),
                  "bugtracking.sdk.version" to BugTrackLogEventAttributeValue("string", "8.11.1"),
                  "bugtracking.trace.parent_span_id" to
                    BugTrackLogEventAttributeValue("string", "f28b86350e534671"),
                  "custom.boolean" to BugTrackLogEventAttributeValue("boolean", true),
                  "custom.point2" to
                    BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, Point(21, 31)),
                  "custom.double" to BugTrackLogEventAttributeValue("double", 11.12.toDouble()),
                  "custom.point" to BugTrackLogEventAttributeValue("string", Point(20, 30)),
                  "custom.integer" to BugTrackLogEventAttributeValue("integer", 10),
                )
              it.severityNumber = 10
            },
        ),
      )
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    val expected = sanitizedFile("json/bugtracking_logs.json")
    val actual = serialize(fixture.getSut())
    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/bugtracking_logs.json")
    val actual = deserialize(expectedJson)
    val actualJson = serialize(actual)
    assertEquals(expectedJson, actualJson)
  }

  // Helper

  private fun sanitizedFile(path: String): String =
    FileFromResources.invoke(path).replace(Regex("[\n\r]"), "").replace(" ", "")

  private fun serialize(jsonSerializable: JsonSerializable): String {
    val wrt = StringWriter()
    val jsonWrt = JsonObjectWriter(wrt, 100)
    jsonSerializable.serialize(jsonWrt, fixture.logger)
    return wrt.toString()
  }

  private fun deserialize(json: String): BugTrackLogEvents {
    val reader = JsonObjectReader(StringReader(json))
    return BugTrackLogEvents.Deserializer().deserialize(reader, fixture.logger)
  }

  companion object {
    data class Point(val x: Int, val y: Int) {
      override fun toString(): String = "Point{x:$x,y:$y}-Hello"
    }
  }
}
