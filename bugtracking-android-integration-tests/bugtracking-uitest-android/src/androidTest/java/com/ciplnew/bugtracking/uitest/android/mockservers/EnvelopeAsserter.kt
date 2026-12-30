package com.ciplnew.bugtracking.uitest.android.mockservers

import com.ciplnew.bugtracking.ProfilingTraceData
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.android.core.AndroidLogger
import com.ciplnew.bugtracking.assertEnvelopeEvent
import com.ciplnew.bugtracking.assertEnvelopeItem
import com.ciplnew.bugtracking.assertEnvelopeProfile
import com.ciplnew.bugtracking.assertEnvelopeTransaction
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import okhttp3.mockwebserver.MockResponse

/**
 * Class to make assertions on an envelope caught by [MockRelay]. It contains the sent envelope and
 * the returned response, too.
 */
class EnvelopeAsserter(val envelope: BugTrackEnvelope, val response: MockResponse) {
  /** List of items to assert. */
  val unassertedItems = envelope.items.toMutableList()

  /**
   * Asserts an envelope item of [T] exists and returns the first one. The asserted item is then
   * removed from internal list of unasserted items.
   */
  inline fun <reified T> assertItem(): T =
    assertEnvelopeItem(unassertedItems) { index, item ->
      unassertedItems.removeAt(index)
      return item
    }

  /**
   * Asserts a transaction exists and returns the first one. It is then removed from internal list
   * of unasserted items.
   */
  fun assertEvent(): BugTrackEvent =
    assertEnvelopeEvent(unassertedItems, AndroidLogger()) { index, item ->
      unassertedItems.removeAt(index)
      return item
    }

  /**
   * Asserts a transaction exists and returns the first one. It is then removed from internal list
   * of unasserted items.
   */
  fun assertTransaction(): BugTrackTransaction =
    assertEnvelopeTransaction(unassertedItems, AndroidLogger()) { index, item ->
      unassertedItems.removeAt(index)
      return item
    }

  /**
   * Asserts a profile exists and returns the first one. It is then removed from internal list of
   * unasserted items.
   */
  inline fun assertProfile(): ProfilingTraceData =
    assertEnvelopeProfile(unassertedItems) { index, item ->
      unassertedItems.removeAt(index)
      return item
    }

  /** Asserts there are no other items in the envelope. */
  fun assertNoOtherItems() {
    if (unassertedItems.isNotEmpty()) {
      throw AssertionError("There were other items: $unassertedItems")
    }
  }
}
