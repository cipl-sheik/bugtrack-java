package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.FileFromResources
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.JsonObjectReader
import com.ciplnew.bugtracking.JsonObjectWriter
import java.io.StringReader
import java.io.StringWriter
import kotlin.test.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackIdSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() = BugTrackId("afcb46b1140ade5187c4bbb5daa804df")
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    val expectedJson = sanitizedFile("json/bugtracking_id.json")
    val actualJson = serialize(fixture.getSut())
    assertEquals(expectedJson, actualJson)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/bugtracking_id.json")
    val actual = deserialize(expectedJson)
    assertEquals(fixture.getSut(), actual)
  }

  // Helper

  private fun sanitizedFile(path: String): String =
    FileFromResources.invoke(path).replace(Regex("[\n\r]"), "").replace(" ", "")

  private fun serialize(src: BugTrackId): String {
    val wrt = StringWriter()
    val jsonWrt = JsonObjectWriter(wrt, 100)
    jsonWrt.beginObject()
    jsonWrt.name("bugtracking_id")
    src.serialize(jsonWrt, fixture.logger)
    jsonWrt.endObject()
    return wrt.toString()
  }

  private fun deserialize(json: String): BugTrackId {
    val reader = JsonObjectReader(StringReader(json))
    reader.beginObject()
    reader.nextName()
    return BugTrackId.Deserializer().deserialize(reader, fixture.logger)
  }
}
