package com.ciplnew.bugtracking.android.core

import android.content.Context
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.BugTrackLevel
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class NdkIntegrationTest {
  private class Fixture {
    val scopes = mock<IScopes>()
    val logger = mock<ILogger>()

    fun getSut(clazz: Class<*>? = BugTrackNdk::class.java): NdkIntegration = NdkIntegration(clazz)

    fun getSut(context: Context, clazz: Class<*>): NdkIntegration = NdkIntegration(context, clazz)
  }

  private val fixture = Fixture()

  @Test
  fun `NdkIntegration calls init method`() {
    val integration = fixture.getSut()

    val options = getOptions()

    integration.register(fixture.scopes, options)

    verify(fixture.logger, never()).log(eq(BugTrackLevel.ERROR), any<String>(), any())
    assertTrue(options.isEnableNdk)
    assertTrue(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration calls close method`() {
    val integration = fixture.getSut()

    val options = getOptions()

    integration.register(fixture.scopes, options)

    assertTrue(options.isEnableNdk)
    assertTrue(options.isEnableScopeSync)

    integration.close()

    verify(fixture.logger, never()).log(eq(BugTrackLevel.ERROR), any<String>(), any())
    assertFalse(options.isEnableNdk)
    assertFalse(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration won't init if ndk integration is disabled`() {
    val integration = fixture.getSut()

    val options = getOptions(enableNdk = false)

    integration.register(fixture.scopes, options)

    verify(fixture.logger, never()).log(eq(BugTrackLevel.ERROR), any<String>(), any())

    assertFalse(options.isEnableNdk)
    assertFalse(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration won't init if BugTrackNdk class is not available`() {
    val integration = fixture.getSut(null)

    val options = getOptions()

    integration.register(fixture.scopes, options)

    verify(fixture.logger, never()).log(eq(BugTrackLevel.ERROR), any<String>(), any())

    assertFalse(options.isEnableNdk)
    assertFalse(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration won't init if init method is not available`() {
    val integration = fixture.getSut(BugTrackNdkNoInit::class.java)

    val options = getOptions()

    integration.register(fixture.scopes, options)

    verify(fixture.logger).log(eq(BugTrackLevel.ERROR), any<String>(), any())

    assertFalse(options.isEnableNdk)
    assertFalse(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration falls back to init without context`() {
    val integration = fixture.getSut(mock<Context>(), BugTrackNdk::class.java)

    val options = getOptions()

    integration.register(fixture.scopes, options)

    verify(fixture.logger).log(eq(BugTrackLevel.WARNING), any<String>())
    verify(fixture.logger, never()).log(eq(BugTrackLevel.ERROR), any<String>(), any())
    assertTrue(options.isEnableNdk)
    assertTrue(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration won't close if close method is not available`() {
    val integration = fixture.getSut(BugTrackNdkNoClose::class.java)

    val options = getOptions()

    integration.register(fixture.scopes, options)

    assertTrue(options.isEnableNdk)
    assertTrue(options.isEnableScopeSync)

    integration.close()

    verify(fixture.logger).log(eq(BugTrackLevel.ERROR), any<String>(), any())
    assertFalse(options.isEnableNdk)
    assertFalse(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration won't init if init throws`() {
    val integration = fixture.getSut(BugTrackNdkThrows::class.java)

    val options = getOptions()

    integration.register(fixture.scopes, options)

    verify(fixture.logger).log(eq(BugTrackLevel.ERROR), any<String>(), any())

    assertFalse(options.isEnableNdk)
    assertFalse(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration won't init if cache dir is null`() {
    val integration = fixture.getSut()

    val options = getOptions(cacheDir = null)

    integration.register(fixture.scopes, options)

    verify(fixture.logger).log(eq(BugTrackLevel.ERROR), any())

    assertFalse(options.isEnableNdk)
    assertFalse(options.isEnableScopeSync)
  }

  @Test
  fun `NdkIntegration won't init if cache dir is empty`() {
    val integration = fixture.getSut()

    val options = getOptions(cacheDir = "")

    integration.register(fixture.scopes, options)

    verify(fixture.logger).log(eq(BugTrackLevel.ERROR), any())

    assertFalse(options.isEnableNdk)
    assertFalse(options.isEnableScopeSync)
  }

  private fun getOptions(
    enableNdk: Boolean = true,
    cacheDir: String? = "abc",
  ): BugTrackAndroidOptions =
    BugTrackAndroidOptions().apply {
      setLogger(fixture.logger)
      isDebug = true
      isEnableNdk = enableNdk
      cacheDirPath = cacheDir
    }

  private class BugTrackNdkNoInit

  private class BugTrackNdkThrows {
    companion object {
      @JvmStatic fun init(options: BugTrackAndroidOptions): Unit = throw RuntimeException("damn")
    }
  }

  private class BugTrackNdkNoClose {
    companion object {
      @JvmStatic fun init(options: BugTrackAndroidOptions) {}
    }
  }
}
