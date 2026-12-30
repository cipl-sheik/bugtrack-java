package com.ciplnew.bugtracking.android.ndk.outproc

import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.android.core.BugTrackAndroidOptions
import com.ciplnew.bugtracking.ndk.NdkOptions
import kotlin.test.assertFailsWith
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class NativeBackendTest {
  @Test
  fun `defaults missing traces sample rate to zero`() {
    initialize({ tracesSampleRate = null }) { assertThat(it.tracesSampleRate).isEqualTo(0.0f) }
  }

  @Test
  fun `propagates traces sample rate`() {
    initialize({ tracesSampleRate = 0.75 }) { assertThat(it.tracesSampleRate).isEqualTo(0.75f) }
  }

  @Test
  fun `does not enable app hang tracking by default`() {
    initialize {
      assertThat(it.isEnableAppHangTracking).isFalse()
      assertThat(it.appHangTimeoutMillis).isEqualTo(5000L)
    }
  }

  @Test
  fun `propagates app hang tracking options`() {
    initialize(
      {
        isEnableNdkAppHangTracking = true
        ndkAppHangTimeoutIntervalMillis = 2000
      },
    ) {
      assertThat(it.isEnableAppHangTracking).isTrue()
      assertThat(it.appHangTimeoutMillis).isEqualTo(2000L)
    }
  }

  @Test
  fun `fails without a context`() {
    assertFailsWith<IllegalStateException> { BugTrackNdkOutproc.init(options()) }
  }

  private fun options() =
    BugTrackAndroidOptions().apply {
      dsn = "https://key@bugtracking.io/proj"
      cacheDirPath = "/cache"
    }

  private fun initialize(
    configure: BugTrackAndroidOptions.() -> Unit = {},
    verify: (NdkOptions) -> Unit,
  ) {
    val context = mock<Context>()
    val options = options().apply(configure)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      Mockito.mockStatic(BugTrackNdkCrashService::class.java).use { service ->
        var captured: NdkOptions? = null
        native
          .`when`<Any> { com.ciplnew.bugtracking.ndk.BugTrackNdk.init(any<NdkOptions>()) }
          .doAnswer { captured = it.arguments[0] as NdkOptions }
        service
          .`when`<BugTrackNdkCrashService.Connection> {
            BugTrackNdkCrashService.start(context, options)
          }
          .thenReturn(mock<BugTrackNdkCrashService.Connection>())

        BugTrackNdkOutproc.init(context, options)

        service.verify { BugTrackNdkCrashService.start(context, options) }
        assertThat(captured).isNotNull()
        verify(captured!!)
      }
    }
  }
}
