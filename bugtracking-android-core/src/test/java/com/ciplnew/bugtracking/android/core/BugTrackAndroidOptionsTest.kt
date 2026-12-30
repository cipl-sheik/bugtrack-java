package com.ciplnew.bugtracking.android.core

import com.ciplnew.bugtracking.ITransactionProfiler
import com.ciplnew.bugtracking.NoOpTransactionProfiler
import com.ciplnew.bugtracking.protocol.DebugImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.mockito.kotlin.mock

class BugTrackAndroidOptionsTest {
  @Test
  fun `init should raise maxCacheItems to 100 and keep maxQueueSize at 30`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    assertEquals(100, bugtrackingOptions.maxCacheItems)
    assertEquals(30, bugtrackingOptions.maxQueueSize)
  }

  @Test
  fun `init should set clientName`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    val clientName = "${BuildConfig.BUGTRACK_ANDROID_SDK_NAME}/${BuildConfig.VERSION_NAME}"

    assertEquals(clientName, bugtrackingOptions.bugtrackingClientName)
  }

  @Test
  fun `init should set SdkVersion`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertNotNull(bugtrackingOptions.sdkVersion)
    val sdkVersion = bugtrackingOptions.sdkVersion!!

    assertEquals(BuildConfig.BUGTRACK_ANDROID_SDK_NAME, sdkVersion.name)
    assertEquals(BuildConfig.VERSION_NAME, sdkVersion.version)

    assertTrue(
      sdkVersion.packageSet.any {
        it.name == "maven:io.github.cipl-sheik:bugtracking-android-core" && it.version == BuildConfig.VERSION_NAME
      },
    )

    assertTrue(
      sdkVersion.packageSet.any {
        it.name == "maven:io.github.cipl-sheik:bugtracking" && it.version == BuildConfig.VERSION_NAME
      },
    )
  }

  @Test
  fun `init should set NoOpDebugImagesLoader`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertEquals(NoOpDebugImagesLoader.getInstance(), bugtrackingOptions.debugImagesLoader)
  }

  @Test
  fun `set debugImagesLoader accepts non null value`() {
    val bugtrackingOptions =
      BugTrackAndroidOptions().apply { debugImagesLoader = CustomDebugImagesLoader() }
    assertNotNull(bugtrackingOptions.debugImagesLoader)
  }

  @Test
  fun `init should set NoOpTransactionProfiler`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertEquals(NoOpTransactionProfiler.getInstance(), bugtrackingOptions.transactionProfiler)
  }

  @Test
  fun `set transactionProfiler accepts non null value`() {
    val profiler = mock<ITransactionProfiler>()
    val bugtrackingOptions = BugTrackAndroidOptions().apply { setTransactionProfiler(profiler) }
    assertEquals(profiler, bugtrackingOptions.transactionProfiler)
  }

  @Test
  fun `set transactionProfiler to null is ignored`() {
    val bugtrackingOptions = BugTrackAndroidOptions().apply { setTransactionProfiler(null) }
    assertEquals(NoOpTransactionProfiler.getInstance(), bugtrackingOptions.transactionProfiler)
  }

  @Test
  fun `set transactionProfiler multiple times is ignored`() {
    val profiler = mock<ITransactionProfiler>()
    val bugtrackingOptions =
      BugTrackAndroidOptions().apply {
        setTransactionProfiler(profiler)
        setTransactionProfiler(mock())
      }
    assertEquals(profiler, bugtrackingOptions.transactionProfiler)
  }

  @Test
  fun `enable scope sync by default for Android`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    assertTrue(bugtrackingOptions.isEnableScopeSync)
  }

  @Test
  fun `attach screenshots disabled by default for Android`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    assertFalse(bugtrackingOptions.isAttachScreenshot)
  }

  @Test
  fun `user interaction tracing disabled by default for Android`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    assertFalse(bugtrackingOptions.isEnableUserInteractionTracing)
  }

  @Test
  fun `attach view hierarchy is disabled by default for Android`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    assertFalse(bugtrackingOptions.isAttachViewHierarchy)
  }

  @Test
  fun `native sdk name is null by default`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertNull(bugtrackingOptions.nativeSdkName)
  }

  @Test
  fun `native sdk name can be properly set`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.nativeSdkName = "test_ndk_name"
    assertEquals("test_ndk_name", bugtrackingOptions.nativeSdkName)
  }

  @Test
  fun `native sdk name can be properly set to null`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.nativeSdkName = "test_ndk_name"
    bugtrackingOptions.nativeSdkName = null
    assertNull(bugtrackingOptions.nativeSdkName)
  }

  @Test
  fun `enableScopeSync can be properly disabled`() {
    val options = BugTrackAndroidOptions()
    options.isEnableScopeSync = false

    assertFalse(options.isEnableScopeSync)
  }

  @Test
  fun `performance v2 is enabled by default`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertTrue(bugtrackingOptions.isEnablePerformanceV2)
  }

  @Test
  fun `performance v2 can be disabled`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.isEnablePerformanceV2 = false
    assertFalse(bugtrackingOptions.isEnablePerformanceV2)
  }

  @Test
  fun `standalone app start tracing is disabled by default`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertFalse(bugtrackingOptions.isEnableStandaloneAppStartTracing)
  }

  fun `when options is initialized, enableScopeSync is enabled by default`() {
    assertTrue(BugTrackAndroidOptions().isEnableScopeSync)
  }

  @Test
  fun `ndk handler option defaults to default strategy`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertEquals(
      NdkHandlerStrategy.BUGTRACK_HANDLER_STRATEGY_DEFAULT.value,
      bugtrackingOptions.ndkHandlerStrategy,
    )
  }

  @Test
  fun `ndk handler strategy option can be changed`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.setNativeHandlerStrategy(
      NdkHandlerStrategy.BUGTRACK_HANDLER_STRATEGY_CHAIN_AT_START,
    )
    assertEquals(
      NdkHandlerStrategy.BUGTRACK_HANDLER_STRATEGY_CHAIN_AT_START.value,
      bugtrackingOptions.ndkHandlerStrategy,
    )
  }

  @Test
  fun `ANR warning breadcrumbs are enabled by default`() {
    assertTrue(BugTrackAndroidOptions().isEnableAnrWarningBreadcrumbs)
  }

  @Test
  fun `enableAllAutoBreadcrumbs also switches ANR warning breadcrumbs`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    bugtrackingOptions.enableAllAutoBreadcrumbs(false)
    assertFalse(bugtrackingOptions.isEnableAnrWarningBreadcrumbs)

    bugtrackingOptions.enableAllAutoBreadcrumbs(true)
    assertTrue(bugtrackingOptions.isEnableAnrWarningBreadcrumbs)
  }

  @Test
  fun `system event breadcrumbs extras disabled by default`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    assertFalse(bugtrackingOptions.isEnableSystemEventBreadcrumbsExtras)
  }

  @Test
  fun `system event breadcrumbs extras can be enabled`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.isEnableSystemEventBreadcrumbsExtras = true
    assertTrue(bugtrackingOptions.isEnableSystemEventBreadcrumbsExtras)
  }

  @Test
  fun `anr profiling sample rate is null by default`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    assertNull(bugtrackingOptions.anrProfilingSampleRate)
    assertFalse(bugtrackingOptions.isAnrProfilingEnabled)
  }

  @Test
  fun `anr profiling can be enabled via sample rate`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.anrProfilingSampleRate = 1.0
    assertEquals(1.0, bugtrackingOptions.anrProfilingSampleRate)
    assertTrue(bugtrackingOptions.isAnrProfilingEnabled)
  }

  @Test
  fun `anr profiling can be disabled via null sample rate`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.anrProfilingSampleRate = 1.0
    bugtrackingOptions.anrProfilingSampleRate = null
    assertNull(bugtrackingOptions.anrProfilingSampleRate)
    assertFalse(bugtrackingOptions.isAnrProfilingEnabled)
  }

  @Test
  fun `anr profiling is disabled when sample rate is zero`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.anrProfilingSampleRate = 0.0
    assertFalse(bugtrackingOptions.isAnrProfilingEnabled)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `anr profiling rejects invalid sample rate`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.anrProfilingSampleRate = 2.0
  }

  @Test
  fun `non fatal anr defaults`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    assertNull(bugtrackingOptions.nonFatalAnrSampleRate)
    assertEquals(700L, bugtrackingOptions.nonFatalAnrThresholdMs)
  }

  @Test(expected = IllegalArgumentException::class)
  fun `non fatal anr rejects invalid sample rate`() {
    BugTrackAndroidOptions().nonFatalAnrSampleRate = -0.1
  }

  @Test
  fun `non fatal anr ignores a negative threshold`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    bugtrackingOptions.nonFatalAnrThresholdMs = 1_500

    bugtrackingOptions.nonFatalAnrThresholdMs = -1

    assertEquals(1_500L, bugtrackingOptions.nonFatalAnrThresholdMs)
  }

  @Test
  fun `app hang tracking is disabled by default with a 5s timeout`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertFalse(bugtrackingOptions.isEnableNdkAppHangTracking)
    assertEquals(5000L, bugtrackingOptions.ndkAppHangTimeoutIntervalMillis)
  }

  @Test
  fun `tombstone merge time threshold defaults to 5s and is configurable`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertEquals(5000L, bugtrackingOptions.tombstoneMergeTimeThresholdMillis)

    bugtrackingOptions.tombstoneMergeTimeThresholdMillis = 10000L
    assertEquals(10000L, bugtrackingOptions.tombstoneMergeTimeThresholdMillis)
  }

  @Test
  fun `webView tracing allowed hosts are empty by default and copied when set`() {
    val bugtrackingOptions = BugTrackAndroidOptions()
    assertTrue(bugtrackingOptions.webViewTracing.allowedHosts.isEmpty())

    val hosts = mutableListOf("example.com")
    bugtrackingOptions.webViewTracing.allowedHosts = hosts
    hosts.add("other.com")

    assertEquals(listOf("example.com"), bugtrackingOptions.webViewTracing.allowedHosts)
  }

  private class CustomDebugImagesLoader : IDebugImagesLoader {
    override fun loadDebugImages(): List<DebugImage>? = null

    override fun loadDebugImagesForAddresses(addresses: Set<String>?): Set<DebugImage>? = null

    override fun clearDebugImages() {}
  }
}
