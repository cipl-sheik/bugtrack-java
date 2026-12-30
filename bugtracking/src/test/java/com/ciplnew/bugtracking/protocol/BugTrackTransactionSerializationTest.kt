package com.ciplnew.bugtracking.protocol

import com.ciplnew.bugtracking.DateUtils
import com.ciplnew.bugtracking.FileFromResources
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.JsonObjectReader
import com.ciplnew.bugtracking.JsonObjectWriter
import com.ciplnew.bugtracking.JsonSerializable
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import java.io.StringReader
import java.io.StringWriter
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock

class BugTrackTransactionSerializationTest {

  class Fixture {
    val logger = mock<ILogger>()

    fun getSut() =
      BugTrackTransaction(
          "e54578ec-c9a8-4bce-8e3c-839e6c058fed",
          DateUtils.dateToSeconds(DateUtils.getDateTime("1999-01-17T22:56:36.000Z")),
          DateUtils.dateToSeconds(DateUtils.getDateTime("1999-02-26T00:48:44.000Z")),
          listOf(BugTrackSpanSerializationTest.Fixture().getSut()),
          mapOf(
            "386384cb-1162-49e7-aea1-db913d4fca63" to
              MeasurementValueSerializationTest.Fixture().getSut(),
            "186384cb-1162-49e7-aea1-db913d4fca63" to
              MeasurementValueSerializationTest.Fixture().getSut(0.4000000059604645, "test2"),
          ),
          TransactionInfo(TransactionNameSource.CUSTOM.apiName()),
        )
        .apply { BugTrackBaseEventSerializationTest.Fixture().update(this) }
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
    val expected = sanitizedFile("json/bugtracking_transaction.json")
    val actual = serialize(fixture.getSut())
    assertEquals(expected, actual)
    // There are 1 measurement from the span and 2 from the transaction
    assertEquals(3, fixture.getSut().measurements.size)
  }

  @Test
  fun deserialize() {
    val expectedJson = sanitizedFile("json/bugtracking_transaction.json")
    val actual = deserialize(expectedJson)
    val actualJson = serialize(actual)
    assertEquals(expectedJson, actualJson)
  }

  @Test
  fun `deserialize without measurement unit`() {
    val expectedJson = sanitizedFile("json/bugtracking_transaction_no_measurement_unit.json")
    val actual = deserialize(expectedJson)
    val actualJson = serialize(actual)
    assertEquals(expectedJson, actualJson)
  }

  @Test
  fun `deserialize legacy date format and missing transaction name source`() {
    val expectedJson = sanitizedFile("json/bugtracking_transaction_legacy_date_format.json")
    val actual = deserialize(expectedJson)
    val actualJson = serialize(actual)
    assertEquals(sanitizedFile("json/bugtracking_transaction.json"), actualJson)
  }

  // Helper

  private fun sanitizedFile(path: String): String {
    return FileFromResources.invoke(path).replace(Regex("[\n\r]"), "").replace(" ", "")
  }

  private fun serialize(jsonSerializable: JsonSerializable): String {
    val wrt = StringWriter()
    val jsonWrt = JsonObjectWriter(wrt, 100)
    jsonSerializable.serialize(jsonWrt, fixture.logger)
    return wrt.toString()
  }

  private fun deserialize(json: String): BugTrackTransaction {
    val reader = JsonObjectReader(StringReader(json))
    return BugTrackTransaction.Deserializer().deserialize(reader, fixture.logger)
  }
}
