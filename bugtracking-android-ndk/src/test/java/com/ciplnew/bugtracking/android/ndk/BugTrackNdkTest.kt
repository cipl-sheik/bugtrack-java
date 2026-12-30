package com.ciplnew.bugtracking.android.ndk

import com.ciplnew.bugtracking.android.core.BugTrackAndroidOptions
import com.ciplnew.bugtracking.ndk.NdkOptions
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Test
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer

@Suppress("UnstableApiUsage")
class BugTrackNdkTest {
  class Fixture {
    var capturedOptions: NdkOptions? = null

    fun getSut(
      options: BugTrackAndroidOptions =
        BugTrackAndroidOptions().apply {
          dsn = "https://key@bugtracking.io/proj"
          cacheDirPath = "/cache"
        },
      closure: () -> Unit,
    ) {
      Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { utils ->
        utils
          .`when`<Any> { com.ciplnew.bugtracking.ndk.BugTrackNdk.init(any<NdkOptions>()) }
          .doAnswer { capturedOptions = it.arguments[0] as NdkOptions }
        BugTrackNdk.init(options)
        closure.invoke()
      }
    }
  }

  val fixture = Fixture()

  @Test
  fun `BugTrackNdk calls NDK init`() {
    fixture.getSut { assertNotNull(fixture.capturedOptions) }
  }

  @Test
  fun `BugTrackNdk propagates null tracesSampleRate`() {
    fixture.getSut(
      options =
        BugTrackAndroidOptions().apply {
          dsn = "https://key@bugtracking.io/proj"
          cacheDirPath = "/cache"
          tracesSampleRate = null
        },
    ) {
      assertNotNull(fixture.capturedOptions)
      assertEquals(0.0f, fixture.capturedOptions!!.tracesSampleRate, 0.0001f)
    }
  }

  @Test
  fun `BugTrackNdk propagates non-null tracesSampleRate`() {
    fixture.getSut(
      options =
        BugTrackAndroidOptions().apply {
          dsn = "https://key@bugtracking.io/proj"
          cacheDirPath = "/cache"
          tracesSampleRate = 0.75
        },
    ) {
      assertNotNull(fixture.capturedOptions)
      assertEquals(0.75f, fixture.capturedOptions!!.tracesSampleRate, 0.0001f)
    }
  }

  @Test
  fun `BugTrackNdk does not enable app hang tracking by default`() {
    fixture.getSut {
      assertNotNull(fixture.capturedOptions)
      assertFalse(fixture.capturedOptions!!.isEnableAppHangTracking)
      assertEquals(5000L, fixture.capturedOptions!!.appHangTimeoutMillis)
    }
  }

  @Test
  fun `BugTrackNdk propagates app hang tracking options`() {
    fixture.getSut(
      options =
        BugTrackAndroidOptions().apply {
          dsn = "https://key@bugtracking.io/proj"
          cacheDirPath = "/cache"
          isEnableNdkAppHangTracking = true
          ndkAppHangTimeoutIntervalMillis = 2000
        },
    ) {
      assertNotNull(fixture.capturedOptions)
      assertTrue(fixture.capturedOptions!!.isEnableAppHangTracking)
      assertEquals(2000L, fixture.capturedOptions!!.appHangTimeoutMillis)
    }
  }
}
