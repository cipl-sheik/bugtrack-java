package com.ciplnew.bugtracking.rrweb

import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.JsonDeserializer
import com.ciplnew.bugtracking.JsonSerializable
import com.ciplnew.bugtracking.ObjectReader
import com.ciplnew.bugtracking.ObjectWriter
import com.ciplnew.bugtracking.protocol.SerializationUtils.deserializeJson
import com.ciplnew.bugtracking.protocol.SerializationUtils.sanitizedFile
import com.ciplnew.bugtracking.protocol.SerializationUtils.serializeToString
import com.ciplnew.bugtracking.rrweb.RRWebEventType.Custom
import com.ciplnew.bugtracking.vendor.gson.stream.JsonToken
import kotlin.test.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class RRWebEventSerializationTest {
  /** Make subclass, as `RRWebEvent` initializers are protected. */
  class Sut : RRWebEvent(), JsonSerializable {
    override fun serialize(writer: ObjectWriter, logger: ILogger) {
      writer.beginObject()
      Serializer().serialize(this, writer, logger)
      writer.endObject()
    }

    class Deserializer : JsonDeserializer<Sut> {
      override fun deserialize(reader: ObjectReader, logger: ILogger): Sut {
        val sut = Sut()
        reader.beginObject()

        val baseEventDeserializer = RRWebEvent.Deserializer()
        do {
          val nextName = reader.nextName()
          baseEventDeserializer.deserializeValue(sut, nextName, reader, logger)
        } while (reader.hasNext() && reader.peek() == JsonToken.NAME)
        reader.endObject()
        return sut
      }
    }
  }

  class Fixture {
    val logger = mock<ILogger>()

    fun update(rrWebEvent: RRWebEvent) {
      rrWebEvent.apply {
        type = Custom
        timestamp = 9999999
      }
    }
  }

  private val fixture = Fixture()

  @Test
  fun serialize() {
    val expected = sanitizedFile("json/rrweb_event.json")
    val sut = Sut().apply { fixture.update(this) }
    val actual = serializeToString(sut, fixture.logger)

    assertEquals(expected, actual)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/rrweb_event.json")
    val actual = deserializeJson(expectedJson, Sut.Deserializer(), fixture.logger)
    val actualJson = serializeToString(actual, fixture.logger)

    assertEquals(expectedJson, actualJson)
  }
}
