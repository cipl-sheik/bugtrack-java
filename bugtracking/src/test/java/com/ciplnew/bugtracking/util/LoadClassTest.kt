package com.ciplnew.bugtracking.util

import com.google.common.truth.Truth.assertThat
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LoadClassTest {
  @Test
  fun `isClassAvailable uses known build-time results and reflects unknown classes`() {
    LoadClass.classAvailability =
      mapOf(
        "com.ciplnew.bugtracking.BugTrackEvent" to false,
        "com.ciplnew.bugtracking.ThisClassDoesNotExist" to true,
      )

    try {
      val loadClass = LoadClass()
      assertThat(loadClass.isClassAvailable("com.ciplnew.bugtracking.BugTrackEvent", null as com.ciplnew.bugtracking.ILogger?))
        .isFalse()
      assertThat(
          loadClass.isClassAvailable(
            "com.ciplnew.bugtracking.ThisClassDoesNotExist",
            null as com.ciplnew.bugtracking.ILogger?,
          ),
        )
        .isTrue()
      assertThat(loadClass.isClassAvailable("com.ciplnew.bugtracking.BugTrack", null as com.ciplnew.bugtracking.ILogger?))
        .isTrue()
    } finally {
      LoadClass.classAvailability = null
    }
  }

  @Test
  fun `loadClass returns the class when it is available`() {
    assertNotNull(LoadClass().loadClass("com.ciplnew.bugtracking.BugTrackEvent", null))
  }

  @Test
  fun `loadClass returns null when the class is not available`() {
    assertNull(LoadClass().loadClass("com.ciplnew.bugtracking.ThisClassDoesNotExist", null))
  }

  @Test
  fun `isClassAvailable reflects whether the class is on the classpath`() {
    val loadClass = LoadClass()
    assertNotNull(loadClass.loadClass("com.ciplnew.bugtracking.BugTrackEvent", null))
    assertFalse(
      loadClass.isClassAvailable("com.ciplnew.bugtracking.ThisClassDoesNotExist", null as com.ciplnew.bugtracking.ILogger?),
    )
  }

  @Test
  fun `isClassAvailable does not run the static initializer of the probed class`() {
    // Reading the flag initializes the flag holder, not the probe.
    assertFalse(IsClassAvailableNoInitFlag.initialized)

    // Obtaining the name via ::class.java does not initialize the probe either.
    LoadClass()
      .isClassAvailable(IsClassAvailableNoInitProbe::class.java.name, null as com.ciplnew.bugtracking.ILogger?)

    // Availability probing must not trigger the probe's static initializer.
    assertFalse(IsClassAvailableNoInitFlag.initialized)
  }

  @Test
  fun `loadClass runs the static initializer of the loaded class`() {
    assertFalse(LoadClassInitFlag.initialized)

    LoadClass().loadClass(LoadClassInitProbe::class.java.name, null)

    assertTrue(LoadClassInitFlag.initialized)
  }
}

private object IsClassAvailableNoInitFlag {
  @JvmField var initialized = false
}

private object IsClassAvailableNoInitProbe {
  init {
    IsClassAvailableNoInitFlag.initialized = true
  }
}

private object LoadClassInitFlag {
  @JvmField var initialized = false
}

private object LoadClassInitProbe {
  init {
    LoadClassInitFlag.initialized = true
  }
}
