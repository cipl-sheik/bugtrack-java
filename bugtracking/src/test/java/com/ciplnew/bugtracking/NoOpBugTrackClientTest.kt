package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.test.callMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.mockito.kotlin.mock

class NoOpBugTrackClientTest {
  private var sut: NoOpBugTrackClient = NoOpBugTrackClient.getInstance()

  @Test fun `client is always disabled`() = assertFalse(sut.isEnabled)

  @Test
  fun `captureEvent returns empty BugTrackId`() =
    assertEquals(BugTrackId.EMPTY_ID, sut.callMethod("captureEvent", BugTrackEvent::class.java, null))

  @Test
  fun `captureException returns empty BugTrackId`() =
    assertEquals(BugTrackId.EMPTY_ID, sut.callMethod("captureException", Throwable::class.java, null))

  @Test
  fun `captureMessage returns empty BugTrackId`() =
    assertEquals(
      BugTrackId.EMPTY_ID,
      sut.callMethod(
        "captureMessage",
        parameterTypes = arrayOf(String::class.java, BugTrackLevel::class.java),
        null,
        null,
      ),
    )

  @Test
  fun `captureEnvelope returns empty BugTrackId`() =
    assertEquals(BugTrackId.EMPTY_ID, sut.captureEnvelope(mock()))

  @Test
  fun `captureFeedback returns empty BugTrackId`() =
    assertEquals(BugTrackId.EMPTY_ID, sut.captureFeedback(mock(), mock(), mock()))

  @Test
  fun `close does not affect captureEvent`() {
    sut.close()
    assertEquals(BugTrackId.EMPTY_ID, sut.callMethod("captureEvent", BugTrackEvent::class.java, null))
  }

  @Test
  fun `close with isRestarting true does not affect captureEvent`() {
    sut.close(true)
    assertEquals(BugTrackId.EMPTY_ID, sut.callMethod("captureEvent", BugTrackEvent::class.java, null))
  }

  @Test
  fun `close with isRestarting false does not affect captureEvent`() {
    sut.close(false)
    assertEquals(BugTrackId.EMPTY_ID, sut.callMethod("captureEvent", BugTrackEvent::class.java, null))
  }

  @Test
  fun `close does not affect captureException`() {
    sut.close()
    assertEquals(BugTrackId.EMPTY_ID, sut.callMethod("captureException", Throwable::class.java, null))
  }

  @Test
  fun `close does not affect captureMessage`() {
    sut.close()
    assertEquals(
      BugTrackId.EMPTY_ID,
      sut.callMethod(
        "captureMessage",
        parameterTypes = arrayOf(String::class.java, BugTrackLevel::class.java),
        null,
        null,
      ),
    )
  }

  @Test
  fun `captureTransaction returns empty BugTrackId`() =
    assertEquals(BugTrackId.EMPTY_ID, sut.captureTransaction(mock(), mock()))

  @Test
  fun `captureProfileChunk returns empty BugTrackId`() =
    assertEquals(BugTrackId.EMPTY_ID, sut.captureProfileChunk(mock(), mock()))

  @Test
  fun `captureCheckIn returns empty id`() {
    assertEquals(BugTrackId.EMPTY_ID, sut.captureCheckIn(mock(), mock(), mock()))
  }
}
