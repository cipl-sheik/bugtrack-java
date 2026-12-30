package com.ciplnew.bugtracking

import com.ciplnew.bugtracking.util.Platform
import com.ciplnew.bugtracking.util.PlatformTestManipulator
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

class BugTrackAutoDateProviderTest {
  val javaNinePlus = Platform.isJavaNinePlus()

  @AfterTest
  fun restorePlatform() {
    PlatformTestManipulator.pretendJavaNinePlus(javaNinePlus)
  }

  @Test
  fun `uses BugTrackInstantDate on Java9+`() {
    PlatformTestManipulator.pretendJavaNinePlus(true)
    val now = BugTrackAutoDateProvider().now()
    assertTrue(now is BugTrackInstantDate)
  }

  @Test
  fun `uses BugTrackNanotimeDate on Java8`() {
    PlatformTestManipulator.pretendJavaNinePlus(false)
    val now = BugTrackAutoDateProvider().now()
    assertTrue(now is BugTrackNanotimeDate)
  }
}
