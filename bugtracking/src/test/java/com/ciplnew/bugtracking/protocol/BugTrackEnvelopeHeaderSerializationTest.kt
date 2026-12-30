package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.DateUtils
import com.ciplnew.bugtracking.FileFromResources
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.JsonObjectReader
import com.ciplnew.bugtracking.JsonObjectWriter
import com.ciplnew.bugtracking.JsonSerializable
import com.ciplnew.bugtracking.BugTrackEnvelopeHeader
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.TraceContextSerializationTest
import java.io.StringReader
import java.io.StringWriter
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackEnvelopeHeaderSerializationTest {
  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      BugTrackEnvelopeHeader(
          BugTrackIdSerializationTest.Fixture().getSut(),
          SdkVersionSerializationTest.Fixture().getSut(),
          TraceContextSerializationTest.Fixture().getSut(),
        )
        .apply { sentAt = DateUtils.getDateTime("2020-02-07T14:16:00.000Z") }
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
    val expected = sanitizedFile("json/bugtracking_envelope_header.json")
    val actual = serialize(fixture.getSut())
    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/bugtracking_envelope_header.json")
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

  private fun deserialize(json: String): BugTrackEnvelopeHeader {
    val reader = JsonObjectReader(StringReader(json))
    return BugTrackEnvelopeHeader.Deserializer().deserialize(reader, fixture.logger)
  }
}
