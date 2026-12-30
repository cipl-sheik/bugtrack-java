package com.ciplnew.bugtracking.android.core

import com.ciplnew.bugtracking.BugTrackNanotimeDate
import kotlin.test.Test
import kotlin.test.assertTrue

class BugTrackAndroidDateProviderTest {
  @Test
  fun `provides BugTrackInstantDate on newer Android API levels`() {
    val date = BugTrackAndroidDateProvider().now()
    assertTrue(date is BugTrackNanotimeDate)
  }
}
