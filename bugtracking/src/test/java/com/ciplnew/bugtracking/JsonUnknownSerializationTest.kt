package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.protocol.App
import com.ciplnew.bugtracking.protocol.Browser
import com.ciplnew.bugtracking.protocol.DebugImage
import com.ciplnew.bugtracking.protocol.DebugMeta
import com.ciplnew.bugtracking.protocol.Device
import com.ciplnew.bugtracking.protocol.Geo
import com.ciplnew.bugtracking.protocol.Gpu
import com.ciplnew.bugtracking.protocol.Mechanism
import com.ciplnew.bugtracking.protocol.Message
import com.ciplnew.bugtracking.protocol.OperatingSystem
import com.ciplnew.bugtracking.protocol.Request
import com.ciplnew.bugtracking.protocol.SdkInfo
import com.ciplnew.bugtracking.protocol.SdkVersion
import com.ciplnew.bugtracking.protocol.BugTrackEnvelopeHeaderSerializationTest
import com.ciplnew.bugtracking.protocol.BugTrackEnvelopeItemHeaderSerializationTest
import com.ciplnew.bugtracking.protocol.BugTrackException
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.protocol.BugTrackPackage
import com.ciplnew.bugtracking.protocol.BugTrackRuntime
import com.ciplnew.bugtracking.protocol.BugTrackSpan
import com.ciplnew.bugtracking.protocol.BugTrackSpanSerializationTest
import com.ciplnew.bugtracking.protocol.BugTrackStackFrame
import com.ciplnew.bugtracking.protocol.BugTrackStackTrace
import com.ciplnew.bugtracking.protocol.BugTrackThread
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import com.ciplnew.bugtracking.protocol.BugTrackTransactionSerializationTest
import com.ciplnew.bugtracking.protocol.SessionSerializationTest
import com.ciplnew.bugtracking.protocol.User
import java.io.StringReader
import java.io.StringWriter
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** Test serialization/deserialization for all classes implementing JsonUnknown */
@RunWith(Parameterized::class)
class JsonUnknownSerializationTest(
  private val jsonUnknown: JsonUnknown,
  private val jsonSerializable: JsonSerializable,
  private val deserializer: (JsonObjectReader, ILogger) -> JsonUnknown,
) {
  companion object {
    @JvmStatic
    @Parameterized.Parameters(name = "{0}")
    fun data(): Collection<Array<Any>> {
      val app = givenJsonUnknown(App())
      val breadcrumb = givenJsonUnknown(Breadcrumb())
      val browser = givenJsonUnknown(Browser())
      val debugImage = givenJsonUnknown(DebugImage())
      val debugMeta = givenJsonUnknown(DebugMeta())
      val device = givenJsonUnknown(Device())
      val gpu = givenJsonUnknown(Gpu())
      val mechanism = givenJsonUnknown(Mechanism())
      val message = givenJsonUnknown(Message())
      val operatingSystem = givenJsonUnknown(OperatingSystem())
      val request = givenJsonUnknown(Request())
      val sdkInfo = givenJsonUnknown(SdkInfo())
      val bugtrackingEnvelopeHeader =
        givenJsonUnknown(BugTrackEnvelopeHeaderSerializationTest.Fixture().getSut())
      val bugtrackingEnvelopeItemHeader =
        givenJsonUnknown(BugTrackEnvelopeItemHeaderSerializationTest.Fixture().getSut())
      val bugtrackingEvent = givenJsonUnknown(BugTrackEvent())
      val bugtrackingException = givenJsonUnknown(BugTrackException())
      val bugtrackingPackage =
        givenJsonUnknown(
          BugTrackPackage(
            "b59a1949-9950-4203-b394-ddd8d02c9633",
            "3d7790f3-7f32-43f7-b82f-9f5bc85205a8",
          ),
        )
      val bugtrackingRuntime = givenJsonUnknown(BugTrackRuntime())
      val bugtrackingSpan = givenJsonUnknown(BugTrackSpanSerializationTest.Fixture().getSut())
      val bugtrackingStackFrame = givenJsonUnknown(BugTrackStackFrame())
      val bugtrackingStackTrace = givenJsonUnknown(BugTrackStackTrace())
      val bugtrackingThread = givenJsonUnknown(BugTrackThread())
      val bugtrackingLockReason = givenJsonUnknown(BugTrackLockReason())
      val bugtrackingTransaction =
        givenJsonUnknown(BugTrackTransactionSerializationTest.Fixture().getSut())
      val session = givenJsonUnknown(SessionSerializationTest.Fixture().getSut())
      val skdVersion =
        givenJsonUnknown(
          SdkVersion(
            "3e934135-3f2b-49bc-8756-9f025b55143e",
            "3e31738e-4106-42d0-8be2-4a3a1bc648d3",
          ),
        )
      val spanContext = givenJsonUnknown(SpanContext("c2fb8fee2e2b49758bcb67cda0f713c7"))
      val traceContext = givenJsonUnknown(TraceContextSerializationTest.Fixture().getSut())
      val user = givenJsonUnknown(User())
      val userFeedback =
        givenJsonUnknown(UserFeedback(BugTrackId("c2fb8fee2e2b49758bcb67cda0f713c7")))
      val geo = givenJsonUnknown(Geo())

      // Same instance for first and second param, so we cann access both JsonUnknown and
      // JsonSerializable in the test method. Third param is the method reference, so we
      // don't have to deal with generics.
      return listOf(
        arrayOf(app, app, App.Deserializer()::deserialize),
        arrayOf(breadcrumb, breadcrumb, Breadcrumb.Deserializer()::deserialize),
        arrayOf(browser, browser, Browser.Deserializer()::deserialize),
        arrayOf(debugImage, debugImage, DebugImage.Deserializer()::deserialize),
        arrayOf(debugMeta, debugMeta, DebugMeta.Deserializer()::deserialize),
        arrayOf(device, device, Device.Deserializer()::deserialize),
        arrayOf(gpu, gpu, Gpu.Deserializer()::deserialize),
        arrayOf(mechanism, mechanism, Mechanism.Deserializer()::deserialize),
        arrayOf(message, message, Message.Deserializer()::deserialize),
        arrayOf(operatingSystem, operatingSystem, OperatingSystem.Deserializer()::deserialize),
        arrayOf(request, user, Request.Deserializer()::deserialize),
        arrayOf(sdkInfo, sdkInfo, SdkInfo.Deserializer()::deserialize),
        arrayOf(
          bugtrackingEnvelopeHeader,
          bugtrackingEnvelopeHeader,
          BugTrackEnvelopeHeader.Deserializer()::deserialize,
        ),
        arrayOf(
          bugtrackingEnvelopeItemHeader,
          bugtrackingEnvelopeItemHeader,
          BugTrackEnvelopeItemHeader.Deserializer()::deserialize,
        ),
        arrayOf(bugtrackingEvent, bugtrackingEvent, BugTrackEvent.Deserializer()::deserialize),
        arrayOf(bugtrackingException, bugtrackingException, BugTrackException.Deserializer()::deserialize),
        arrayOf(bugtrackingPackage, bugtrackingPackage, BugTrackPackage.Deserializer()::deserialize),
        arrayOf(bugtrackingRuntime, bugtrackingRuntime, BugTrackRuntime.Deserializer()::deserialize),
        arrayOf(bugtrackingSpan, bugtrackingSpan, BugTrackSpan.Deserializer()::deserialize),
        arrayOf(bugtrackingStackFrame, bugtrackingStackFrame, BugTrackStackFrame.Deserializer()::deserialize),
        arrayOf(bugtrackingStackTrace, bugtrackingStackTrace, BugTrackStackTrace.Deserializer()::deserialize),
        arrayOf(bugtrackingThread, bugtrackingThread, BugTrackThread.Deserializer()::deserialize),
        arrayOf(bugtrackingLockReason, bugtrackingLockReason, BugTrackLockReason.Deserializer()::deserialize),
        arrayOf(
          bugtrackingTransaction,
          bugtrackingTransaction,
          BugTrackTransaction.Deserializer()::deserialize,
        ),
        arrayOf(session, session, Session.Deserializer()::deserialize),
        arrayOf(skdVersion, skdVersion, SdkVersion.Deserializer()::deserialize),
        arrayOf(spanContext, spanContext, SpanContext.Deserializer()::deserialize),
        arrayOf(traceContext, traceContext, TraceContext.Deserializer()::deserialize),
        arrayOf(user, user, User.Deserializer()::deserialize),
        arrayOf(userFeedback, userFeedback, UserFeedback.Deserializer()::deserialize),
        arrayOf(geo, geo, Geo.Deserializer()::deserialize),
      )
    }

    private fun <T : JsonUnknown> givenJsonUnknown(jsonUnknown: T): T = jsonUnknown.apply {
      unknown = mapOf("fixture-key" to "fixture-value")
    }
  }

  @Test
  fun `serializing and deserialize app`() {
    val sut = jsonSerializable

    val serialized = serialize(sut)
    val reader = JsonObjectReader(StringReader(serialized))
    val logger = mock<ILogger>()
    val deserialized = deserializer(reader, logger)

    assertEquals(jsonUnknown.unknown, deserialized.unknown)
  }

  @Test
  fun `serializing unknown calls json object writer for app`() {
    val writer: JsonObjectWriter = mock()
    whenever(writer.name(any())).thenReturn(writer)

    val logger: ILogger = mock()
    val sut = jsonSerializable

    sut.serialize(writer, logger)

    verify(writer).name("fixture-key")
    verify(writer).value(logger, "fixture-value")
  }

  // Helper

  private fun serialize(jsonSerializable: JsonSerializable): String {
    val wrt = StringWriter()
    val jsonWrt = JsonObjectWriter(wrt, 100)
    val logger = mock<ILogger>()
    jsonSerializable.serialize(jsonWrt, logger)
    return wrt.toString()
  }
}
