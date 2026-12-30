package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.FileFromResources
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.JsonObjectReader
import com.ciplnew.bugtracking.JsonObjectWriter
import com.ciplnew.bugtracking.JsonSerializable
import com.ciplnew.bugtracking.protocol.profiling.BugTrackProfile
import com.ciplnew.bugtracking.protocol.profiling.BugTrackSample
import com.ciplnew.bugtracking.protocol.profiling.BugTrackThreadMetadata
import java.io.StringReader
import java.io.StringWriter
import kotlin.test.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackProfileSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      BugTrackProfile().apply {
        samples =
          listOf(
            BugTrackSample().apply {
              timestamp = 1753439655.387274
              threadId = "57"
              stackId = 0
            },
            BugTrackSample().apply {
              timestamp = 1753439655.415672
              threadId = "57"
              stackId = 1
            },
          )
        stacks = listOf(listOf(0, 1, 2), listOf(3, 4))
        frames =
          listOf(
            BugTrackStackFrame().apply {
              filename = "sun.nio.ch.Net"
              function = "accept"
              module = "sun.nio.ch.Net"
            },
            BugTrackStackFrame().apply {
              filename = "org.apache.tomcat.util.net.NioEndpoint"
              function = "serverSocketAccept"
              module = "org.apache.tomcat.util.net.NioEndpoint"
              lineno = 519
            },
            BugTrackStackFrame().apply {
              filename = "java.lang.Thread"
              function = "run"
              module = "java.lang.Thread"
              lineno = 840
            },
            BugTrackStackFrame().apply {
              filename = "com.ciplnew.bugtracking.samples.spring.boot.jakarta.quartz.SampleJob"
              function = "execute"
              module = "com.ciplnew.bugtracking.samples.spring.boot.jakarta.quartz.SampleJob"
              lineno = 14
              isInApp = true
            },
            BugTrackStackFrame().apply {
              filename = ""
              function = "Unsafe_Park"
              module = ""
              isInApp = false
            },
          )
        threadMetadata =
          mapOf(
            "57" to
              BugTrackThreadMetadata().apply {
                name = "http-nio-8080-Acceptor"
                priority = 0
              },
          )
      }
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    val expected = sanitizedFile("json/bugtracking_profile.json")
    val actual = serialize(fixture.getSut())
    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/bugtracking_profile.json")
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

  private fun deserialize(json: String): BugTrackProfile {
    val reader = JsonObjectReader(StringReader(json))
    return BugTrackProfile.Deserializer().deserialize(reader, fixture.logger)
  }
}
