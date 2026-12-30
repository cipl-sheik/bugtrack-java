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

class BugTrackPackageSerializationTest {
  private class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      BugTrackPackage("b59a1949-9950-4203-b394-ddd8d02c9633", "3d7790f3-7f32-43f7-b82f-9f5bc85205a8")
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    val expected = sanitizedFile("json/bugtracking_package.json")
    val actual = serialize(fixture.getSut())
    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/bugtracking_package.json")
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

  private fun deserialize(json: String): BugTrackPackage {
    val reader = JsonObjectReader(StringReader(json))
    return BugTrackPackage.Deserializer().deserialize(reader, fixture.logger)
  }
}
