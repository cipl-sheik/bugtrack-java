package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.FileFromResources
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.JsonObjectReader
import com.ciplnew.bugtracking.JsonObjectWriter
import com.ciplnew.bugtracking.JsonSerializable
import java.io.StringReader
import java.io.StringWriter
import kotlin.test.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackRuntimeSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      BugTrackRuntime().apply {
        name = "4ed019c4-9af9-43e0-830e-bfde9fe4461c"
        version = "16534f6b-1670-4bb8-aec2-647a1b97669b"
        rawDescription = "773b5b05-a0f9-4ee6-9f3b-13155c37ad6e"
      }
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    val expected = sanitizedFile("json/bugtracking_runtime.json")
    val actual = serializeToString(fixture.getSut())
    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/bugtracking_runtime.json")
    val actual = deserialize(expectedJson)
    val actualJson = serializeToString(actual)
    assertEquals(expectedJson, actualJson)
  }

  // Helper

  private fun sanitizedFile(path: String): String =
    FileFromResources.invoke(path).replace(Regex("[\n\r]"), "").replace(" ", "")

  private fun serializeToString(jsonSerializable: JsonSerializable): String =
    this.serializeToString { wrt -> jsonSerializable.serialize(wrt, fixture.logger) }

  private fun serializeToString(serialize: (JsonObjectWriter) -> Unit): String {
    val wrt = StringWriter()
    val jsonWrt = JsonObjectWriter(wrt, 100)
    serialize(jsonWrt)
    return wrt.toString()
  }

  private fun deserialize(json: String): BugTrackRuntime {
    val reader = JsonObjectReader(StringReader(json))
    return BugTrackRuntime.Deserializer().deserialize(reader, fixture.logger)
  }
}
