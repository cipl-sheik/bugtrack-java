package com.ciplnew.bugtracking.transport

import com.ciplnew.bugtracking.ISerializer
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.BugTrackEvent
import kotlin.test.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class StdoutTransportTest {
  private class Fixture {
    val serializer = mock<ISerializer>()

    fun getSUT(): ITransport = StdoutTransport(serializer)
  }

  private val fixture = Fixture()

  @Test
  fun `test serializes envelope`() {
    val transport = fixture.getSUT()
    val event = BugTrackEvent()
    val envelope = BugTrackEnvelope.from(fixture.serializer, event, null)

    transport.send(envelope)

    verify(fixture.serializer).serialize(eq(envelope), any())
  }
}
