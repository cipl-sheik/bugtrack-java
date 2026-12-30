package com.ciplnew.bugtracking.android.core

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ciplnew.bugtracking.Breadcrumb
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackLogEvent
import com.ciplnew.bugtracking.BugTrackLogLevel
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.android.core.performance.AppStartMetrics
import java.lang.RuntimeException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BugTrackLogcatAdapterTest {
  private val tag = "my-tag"
  private val commonMsg = "BugTrackLogcatAdapter"
  private val throwable = RuntimeException("Test Exception")

  class Fixture {
    val breadcrumbs = mutableListOf<Breadcrumb>()
    val logs = mutableListOf<BugTrackLogEvent>()

    fun initSut(options: BugTrack.OptionsConfiguration<BugTrackAndroidOptions>? = null) {
      val metadata =
        Bundle().apply { putString(ManifestMetadataReader.DSN, "https://key@bugtracking.io/123") }
      val mockContext = ContextUtilsTestHelper.mockMetaData(metaData = metadata)
      initForTest(mockContext) {
        it.beforeBreadcrumb = BugTrackOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
          breadcrumbs.add(breadcrumb)
          breadcrumb
        }
        it.logs.isEnabled = true
        it.logs.beforeSend =
          BugTrackOptions.Logs.BeforeSendLogCallback { logEvent ->
            logs.add(logEvent)
            logEvent
          }
        options?.configure(it)
      }
    }
  }

  private val fixture = Fixture()

  @AfterTest
  fun `clean up`() {
    AppStartMetrics.getInstance().clear()
    ContextUtils.resetInstance()
    BugTrack.close()
    fixture.breadcrumbs.clear()
    fixture.logs.clear()
  }

  @Test
  fun `verbose log message has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.v(tag, "$commonMsg verbose")
    fixture.breadcrumbs.first().assert(tag, "$commonMsg verbose", BugTrackLevel.DEBUG)
    fixture.logs.first().assert("$commonMsg verbose", BugTrackLogLevel.TRACE)
    assertEquals("auto.log.logcat", fixture.logs.first().attributes?.get("bugtracking.origin")?.value)
  }

  @Test
  fun `info log message has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.i(tag, "$commonMsg info")
    fixture.breadcrumbs.first().assert(tag, "$commonMsg info", BugTrackLevel.INFO)
    fixture.logs.first().assert("$commonMsg info", BugTrackLogLevel.INFO)
  }

  @Test
  fun `debug log message has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.d(tag, "$commonMsg debug")
    fixture.breadcrumbs.first().assert(tag, "$commonMsg debug", BugTrackLevel.DEBUG)
    fixture.logs.first().assert("$commonMsg debug", BugTrackLogLevel.DEBUG)
  }

  @Test
  fun `warning log message has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.w(tag, "$commonMsg warning")
    fixture.breadcrumbs.first().assert(tag, "$commonMsg warning", BugTrackLevel.WARNING)
    fixture.logs.first().assert("$commonMsg warning", BugTrackLogLevel.WARN)
  }

  @Test
  fun `error log message has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.e(tag, "$commonMsg error")
    fixture.breadcrumbs.first().assert(tag, "$commonMsg error", BugTrackLevel.ERROR)
    fixture.logs.first().assert("$commonMsg error", BugTrackLogLevel.ERROR)
  }

  @Test
  fun `wtf log message has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.wtf(tag, "$commonMsg wtf")
    fixture.breadcrumbs.first().assert(tag, "$commonMsg wtf", BugTrackLevel.ERROR)
    fixture.logs.first().assert("$commonMsg wtf", BugTrackLogLevel.FATAL)
  }

  @Test
  fun `e log throwable has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.e(tag, "$commonMsg error exception", throwable)
    fixture.breadcrumbs.first().assert(tag, "$commonMsg error exception", BugTrackLevel.ERROR)
    fixture.logs
      .first()
      .assert("$commonMsg error exception\n${throwable.message}", BugTrackLogLevel.ERROR)
  }

  @Test
  fun `v log throwable has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.v(tag, "$commonMsg verbose exception", throwable)
    fixture.breadcrumbs.first().assert(tag, "$commonMsg verbose exception", BugTrackLevel.DEBUG)
    fixture.logs
      .first()
      .assert("$commonMsg verbose exception\n${throwable.message}", BugTrackLogLevel.TRACE)
  }

  @Test
  fun `i log throwable has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.i(tag, "$commonMsg info exception", throwable)
    fixture.breadcrumbs.first().assert(tag, "$commonMsg info exception", BugTrackLevel.INFO)
    fixture.logs
      .first()
      .assert("$commonMsg info exception\n${throwable.message}", BugTrackLogLevel.INFO)
  }

  @Test
  fun `d log throwable has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.d(tag, "$commonMsg debug exception", throwable)
    fixture.breadcrumbs.first().assert(tag, "$commonMsg debug exception", BugTrackLevel.DEBUG)
    fixture.logs
      .first()
      .assert("$commonMsg debug exception\n${throwable.message}", BugTrackLogLevel.DEBUG)
  }

  @Test
  fun `w log throwable has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.w(tag, "$commonMsg warning exception", throwable)
    fixture.breadcrumbs.first().assert(tag, "$commonMsg warning exception", BugTrackLevel.WARNING)
    fixture.logs
      .first()
      .assert("$commonMsg warning exception\n${throwable.message}", BugTrackLogLevel.WARN)
  }

  @Test
  fun `wtf log throwable has expected content`() {
    fixture.initSut()
    BugTrackLogcatAdapter.wtf(tag, "$commonMsg wtf exception", throwable)
    fixture.breadcrumbs.first().assert(tag, "$commonMsg wtf exception", BugTrackLevel.ERROR)
    fixture.logs
      .first()
      .assert("$commonMsg wtf exception\n${throwable.message}", BugTrackLogLevel.FATAL)
  }

  @Test
  fun `do not send logs if logs is disabled`() {
    fixture.initSut { it.logs.isEnabled = false }

    BugTrackLogcatAdapter.v(tag, "$commonMsg verbose")
    BugTrackLogcatAdapter.i(tag, "$commonMsg info")
    BugTrackLogcatAdapter.d(tag, "$commonMsg debug")
    BugTrackLogcatAdapter.w(tag, "$commonMsg warning")
    BugTrackLogcatAdapter.e(tag, "$commonMsg error")
    BugTrackLogcatAdapter.wtf(tag, "$commonMsg wtf")
    BugTrackLogcatAdapter.e(tag, "$commonMsg error exception", throwable)
    BugTrackLogcatAdapter.v(tag, "$commonMsg verbose exception", throwable)
    BugTrackLogcatAdapter.i(tag, "$commonMsg info exception", throwable)
    BugTrackLogcatAdapter.d(tag, "$commonMsg debug exception", throwable)
    BugTrackLogcatAdapter.w(tag, "$commonMsg warning exception", throwable)
    BugTrackLogcatAdapter.wtf(tag, "$commonMsg wtf exception", throwable)

    assertTrue(fixture.logs.isEmpty())
  }

  @Test
  fun `logs add correct number of breadcrumb`() {
    fixture.initSut()
    BugTrackLogcatAdapter.v(tag, commonMsg)
    BugTrackLogcatAdapter.d(tag, commonMsg)
    BugTrackLogcatAdapter.i(tag, commonMsg)
    BugTrackLogcatAdapter.w(tag, commonMsg)
    BugTrackLogcatAdapter.e(tag, commonMsg)
    BugTrackLogcatAdapter.wtf(tag, commonMsg)
    assertEquals(
      6,
      fixture.breadcrumbs.filter { it.message?.contains("BugTrackLogcatAdapter") ?: false }.size,
    )
  }

  private fun Breadcrumb.assert(
    expectedTag: String,
    expectedMessage: String,
    expectedLevel: BugTrackLevel,
  ) {
    assertEquals(expectedMessage, message)
    assertEquals(expectedTag, data["tag"])
    assertEquals(expectedLevel, level)
    assertEquals("Logcat", category)
  }

  private fun BugTrackLogEvent.assert(expectedMessage: String, expectedLevel: BugTrackLogLevel) {
    assertEquals(expectedMessage, body)
    assertEquals(expectedLevel, level)
  }
}
