package com.ciplnew.bugtracking.android.core

import android.content.Context
import android.content.pm.ProviderInfo
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.test.callMethod
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.use
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.mockito.kotlin.any

@RunWith(AndroidJUnit4::class)
class BugTrackInitProviderTest {
  private var bugtrackingInitProvider = BugTrackInitProvider()

  @BeforeTest
  fun `set up`() {
    BugTrack.close()
    ContextUtils.resetInstance()
  }

  @Test
  fun `when missing applicationId, BugTrackInitProvider throws`() {
    val providerInfo = ProviderInfo()

    val mockContext = ContextUtilsTestHelper.createMockContext()
    providerInfo.authority = BugTrackInitProvider::class.java.name
    assertFailsWith<IllegalStateException> {
      bugtrackingInitProvider.attachInfo(mockContext, providerInfo)
    }
  }

  @Test
  fun `when applicationId is defined, dsn in meta-data, SDK initializes`() {
    val providerInfo = ProviderInfo()

    assertFalse(BugTrack.isEnabled())
    providerInfo.authority = AUTHORITY

    val metaData = Bundle()
    val mockContext = ContextUtilsTestHelper.mockMetaData(metaData = metaData)

    metaData.putString(ManifestMetadataReader.DSN, "https://key@bugtracking.io/123")

    bugtrackingInitProvider.attachInfo(mockContext, providerInfo)

    assertTrue(BugTrack.isEnabled())
  }

  @Test
  fun `when applicationId is defined, dsn in meta-data is empty, SDK doesnt initialize`() {
    val providerInfo = ProviderInfo()

    assertFalse(BugTrack.isEnabled())
    providerInfo.authority = AUTHORITY

    val metaData = Bundle()
    val mockContext = ContextUtilsTestHelper.mockMetaData(metaData = metaData)

    metaData.putString(ManifestMetadataReader.DSN, "")

    bugtrackingInitProvider.attachInfo(mockContext, providerInfo)

    assertFalse(BugTrack.isEnabled())
  }

  @Test
  fun `when applicationId is defined, dsn in meta-data is not set or null, SDK throws exception`() {
    val providerInfo = ProviderInfo()

    assertFalse(BugTrack.isEnabled())
    providerInfo.authority = AUTHORITY

    val metaData = Bundle()
    val mockContext = ContextUtilsTestHelper.mockMetaData(metaData = metaData)

    metaData.putString(ManifestMetadataReader.DSN, null)

    assertFailsWith<IllegalArgumentException> {
      bugtrackingInitProvider.attachInfo(mockContext, providerInfo)
    }
  }

  @Test
  fun `when applicationId is defined, dsn in meta-data is invalid, SDK should throw an error`() {
    val providerInfo = ProviderInfo()

    assertFalse(BugTrack.isEnabled())
    providerInfo.authority = AUTHORITY

    val metaData = Bundle()
    val mockContext = ContextUtilsTestHelper.mockMetaData(metaData = metaData)

    metaData.putString(ManifestMetadataReader.DSN, "invalid dsn")

    assertFailsWith<IllegalArgumentException> {
      bugtrackingInitProvider.attachInfo(mockContext, providerInfo)
    }
  }

  @Test
  fun `when applicationId is defined, auto-init in meta-data is set to false, SDK doesnt initialize`() {
    val providerInfo = ProviderInfo()

    assertFalse(BugTrack.isEnabled())
    providerInfo.authority = AUTHORITY

    val metaData = Bundle()
    val mockContext = ContextUtilsTestHelper.mockMetaData(metaData = metaData)

    metaData.putBoolean(ManifestMetadataReader.AUTO_INIT, false)

    bugtrackingInitProvider.attachInfo(mockContext, providerInfo)

    assertFalse(BugTrack.isEnabled())
  }

  @Test
  fun `when App context is null, do nothing`() {
    val providerInfo = ProviderInfo()

    assertFalse(BugTrack.isEnabled())
    providerInfo.authority = AUTHORITY

    bugtrackingInitProvider.callMethod(
      "attachInfo",
      parameterTypes = arrayOf(Context::class.java, ProviderInfo::class.java),
      null,
      providerInfo,
    )

    assertFalse(BugTrack.isEnabled())
  }

  @Test
  fun `when applicationId is defined, ndk in meta-data is set to false, NDK doesnt initialize`() {
    val bugtrackingOptions = BugTrackAndroidOptions()

    val metaData = Bundle()
    val mockContext = ContextUtilsTestHelper.mockMetaData(metaData = metaData)
    metaData.putBoolean(ManifestMetadataReader.NDK_ENABLE, false)

    AndroidOptionsInitializer.loadDefaultAndMetadataOptions(bugtrackingOptions, mockContext)

    val loadClass = LoadClass()
    val activityFramesTracker = ActivityFramesTracker(loadClass, bugtrackingOptions)
    AndroidOptionsInitializer.installDefaultIntegrations(
      mockContext,
      bugtrackingOptions,
      BuildInfoProvider(AndroidLogger()),
      loadClass,
      activityFramesTracker,
      false,
      false,
      false,
      false,
    )

    AndroidOptionsInitializer.initializeIntegrationsAndProcessors(
      bugtrackingOptions,
      bugtrackingOptions.executorService,
      mockContext,
      BuildInfoProvider(AndroidLogger()),
      loadClass,
      activityFramesTracker,
      false,
    )

    assertFalse(bugtrackingOptions.isEnableNdk)
  }

  @Test
  fun `skips init in compose preview mode`() {
    val providerInfo = ProviderInfo()

    assertFalse(BugTrack.isEnabled())
    providerInfo.authority = AUTHORITY

    val metaData = Bundle()
    metaData.putString(ManifestMetadataReader.DSN, "https://key@bugtracking.io/123")
    val mockContext = ContextUtilsTestHelper.mockMetaData(metaData = metaData)

    Mockito.mockStatic(ContextUtils::class.java).use { contextUtils ->
      contextUtils
        .`when`<Boolean> { ContextUtils.appIsLibraryForComposePreview(any()) }
        .thenReturn(true)
      bugtrackingInitProvider.attachInfo(mockContext, providerInfo)
    }
    assertFalse(BugTrack.isEnabled())
  }

  companion object {
    private const val AUTHORITY = "com.ciplnew.bugtracking.sample.BugTrackInitProvider"
  }
}
