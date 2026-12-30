package com.ciplnew.bugtracking.android.core

import android.content.Context
import android.content.res.AssetManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.CompositePerformanceCollector
import com.ciplnew.bugtracking.DefaultCompositePerformanceCollector
import com.ciplnew.bugtracking.IConnectionStatusProvider
import com.ciplnew.bugtracking.IContinuousProfiler
import com.ciplnew.bugtracking.IDebugManager
import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ISocketTagger
import com.ciplnew.bugtracking.ITransaction
import com.ciplnew.bugtracking.ITransactionProfiler
import com.ciplnew.bugtracking.MainEventProcessor
import com.ciplnew.bugtracking.NoOpContinuousProfiler
import com.ciplnew.bugtracking.NoOpTransactionProfiler
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.android.core.BugTrackAndroidOptions.AndroidUserFeedbackFormHandler
import com.ciplnew.bugtracking.android.core.anr.AnrProfileStore
import com.ciplnew.bugtracking.android.core.anr.AnrStackTrace
import com.ciplnew.bugtracking.android.core.cache.AndroidEnvelopeCache
import com.ciplnew.bugtracking.android.core.hang.HangCollectorSetup
import com.ciplnew.bugtracking.android.core.hang.HangDataCollector
import com.ciplnew.bugtracking.android.core.hang.HangManager
import com.ciplnew.bugtracking.android.core.hang.HangRecord
import com.ciplnew.bugtracking.android.core.hang.HangRecordWriter
import com.ciplnew.bugtracking.android.core.hang.HangSignal
import com.ciplnew.bugtracking.android.core.hang.ThreadHangSignal
import com.ciplnew.bugtracking.android.core.hang.ThreadSampleCollector
import com.ciplnew.bugtracking.android.core.internal.debugmeta.AssetsDebugMetaLoader
import com.ciplnew.bugtracking.android.core.internal.gestures.AndroidViewGestureTargetLocator
import com.ciplnew.bugtracking.android.core.internal.modules.AssetsModulesLoader
import com.ciplnew.bugtracking.android.core.internal.util.AndroidConnectionStatusProvider
import com.ciplnew.bugtracking.android.core.internal.util.AndroidThreadChecker
import com.ciplnew.bugtracking.android.core.performance.AppStartMetrics
import com.ciplnew.bugtracking.android.fragment.FragmentLifecycleIntegration
import com.ciplnew.bugtracking.android.replay.ReplayIntegration
import com.ciplnew.bugtracking.android.timber.BugTrackTimberIntegration
import com.ciplnew.bugtracking.cache.EnvelopeCache
import com.ciplnew.bugtracking.cache.IEnvelopeCache
import com.ciplnew.bugtracking.cache.PersistingOptionsObserver
import com.ciplnew.bugtracking.cache.PersistingScopeObserver
import com.ciplnew.bugtracking.compose.gestures.ComposeGestureTargetLocator
import com.ciplnew.bugtracking.internal.InternalServices
import com.ciplnew.bugtracking.internal.debugmeta.IDebugMetaLoader
import com.ciplnew.bugtracking.internal.modules.IModulesLoader
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.test.DeferredExecutorService
import com.ciplnew.bugtracking.test.ImmediateExecutorService
import com.ciplnew.bugtracking.test.getProperty
import com.ciplnew.bugtracking.time.JavaMonotonicTicker
import com.ciplnew.bugtracking.transport.ITransportGate
import com.ciplnew.bugtracking.util.thread.IThreadChecker
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.annotation.Config

private const val SAAS_DSN = "https://key@o1.ingest.us.bugtracking.io/1"

@RunWith(AndroidJUnit4::class)
class AndroidOptionsInitializerTest {
  class Fixture(val context: Context, private val file: File) {
    val bugtrackingOptions = BugTrackAndroidOptions()
    lateinit var mockContext: Context
    val logger = mock<ILogger>()

    fun initSut(
      metadata: Bundle? = null,
      hasAppContext: Boolean = true,
      useRealContext: Boolean = false,
      configureOptions: BugTrackAndroidOptions.() -> Unit = {},
      configureContext: Context.() -> Unit = {},
      assets: AssetManager? = null,
    ) {
      bugtrackingOptions.executorService = ImmediateExecutorService()
      mockContext =
        if (metadata != null) {
          ContextUtilsTestHelper.mockMetaData(
            mockContext = ContextUtilsTestHelper.createMockContext(hasAppContext),
            metaData = metadata,
            assets = assets,
          )
        } else {
          ContextUtilsTestHelper.createMockContext(hasAppContext)
        }
      whenever(mockContext.cacheDir).thenReturn(file)
      if (mockContext.applicationContext != null) {
        whenever(mockContext.applicationContext.cacheDir).thenReturn(file)
      }
      mockContext.configureContext()
      AndroidOptionsInitializer.loadDefaultAndMetadataOptions(
        bugtrackingOptions,
        if (useRealContext) context else mockContext,
      )

      val loadClass = LoadClass()
      val activityFramesTracker = ActivityFramesTracker(loadClass, bugtrackingOptions)

      AndroidOptionsInitializer.installDefaultIntegrations(
        if (useRealContext) context else mockContext,
        bugtrackingOptions,
        BuildInfoProvider(AndroidLogger()),
        loadClass,
        activityFramesTracker,
        false,
        false,
        false,
        false,
      )

      bugtrackingOptions.configureOptions()
      AndroidOptionsInitializer.initializeIntegrationsAndProcessors(
        bugtrackingOptions,
        bugtrackingOptions.executorService,
        if (useRealContext) context else mockContext,
        BuildInfoProvider(AndroidLogger()),
        loadClass,
        activityFramesTracker,
        false,
      )
    }

    fun initSutWithClassLoader(
      classesToLoad: List<String> = emptyList(),
      loadedClasses: Map<String, Class<*>> = emptyMap(),
      isFragmentAvailable: Boolean = false,
      isTimberAvailable: Boolean = false,
      isReplayAvailable: Boolean = false,
    ) {
      mockContext =
        ContextUtilsTestHelper.mockMetaData(
          mockContext = ContextUtilsTestHelper.createMockContext(hasAppContext = true),
          metaData =
            Bundle().apply { putString(ManifestMetadataReader.DSN, "https://key@bugtracking.io/123") },
        )
      bugtrackingOptions.isDebug = true
      val buildInfo = createBuildInfo()
      val loadClass = createClassMock(classesToLoad)
      loadedClasses.forEach { (name, clazz) ->
        whenever(loadClass.loadClass(eq(name), anyOrNull())).thenReturn(clazz)
      }
      val activityFramesTracker = ActivityFramesTracker(loadClass, bugtrackingOptions)

      AndroidOptionsInitializer.loadDefaultAndMetadataOptions(
        bugtrackingOptions,
        context,
        logger,
        buildInfo,
      )

      AndroidOptionsInitializer.installDefaultIntegrations(
        context,
        bugtrackingOptions,
        buildInfo,
        loadClass,
        activityFramesTracker,
        isFragmentAvailable,
        isTimberAvailable,
        isReplayAvailable,
        false,
      )

      AndroidOptionsInitializer.initializeIntegrationsAndProcessors(
        bugtrackingOptions,
        bugtrackingOptions.executorService,
        context,
        buildInfo,
        loadClass,
        activityFramesTracker,
        isReplayAvailable,
      )
    }

    private fun createBuildInfo(): BuildInfoProvider {
      val buildInfo = mock<BuildInfoProvider>()
      whenever(buildInfo.sdkInfoVersion).thenReturn(Build.VERSION_CODES.LOLLIPOP)
      return buildInfo
    }

    private fun createClassMock(classes: List<String>): LoadClass {
      val loadClassMock = mock<LoadClass>()
      classes.forEach {
        whenever(loadClassMock.loadClass(eq(it), any()))
          .thenReturn(Class.forName(it, false, this::class.java.classLoader))
        whenever(loadClassMock.isClassAvailable(eq(it), any<BugTrackOptions>())).thenReturn(true)
      }
      return loadClassMock
    }
  }

  private lateinit var fixture: Fixture

  @BeforeTest
  fun `set up`() {
    ContextUtils.resetInstance()
    val appContext = ApplicationProvider.getApplicationContext<Context>()
    fixture = Fixture(appContext, appContext.cacheDir)
  }

  @Test
  fun `logger set to AndroidLogger`() {
    fixture.initSut()
    val logger = BugTrackOptions::class.java.declaredFields.first { it.name == "logger" }
    logger.isAccessible = true
    val loggerField = logger.get(fixture.bugtrackingOptions)
    val innerLogger = loggerField.javaClass.declaredFields.first { it.name == "logger" }
    innerLogger.isAccessible = true
    assertTrue(innerLogger.get(loggerField) is AndroidLogger)
  }

  @Test
  fun `flush timeout is set to Android specific default value`() {
    fixture.initSut()
    assertEquals(
      AndroidOptionsInitializer.DEFAULT_FLUSH_TIMEOUT_MS,
      fixture.bugtrackingOptions.flushTimeoutMillis,
    )
  }

  @Test
  fun `flush timeout can be overridden`() {
    fixture.initSut(configureOptions = { flushTimeoutMillis = 1234 })
    assertEquals(1234, fixture.bugtrackingOptions.flushTimeoutMillis)
  }

  @Test
  fun `AndroidEventProcessor added to processors list`() {
    fixture.initSut()
    val actual =
      fixture.bugtrackingOptions.eventProcessors.firstOrNull { it is DefaultAndroidEventProcessor }
    assertNotNull(actual)
  }

  @Test
  fun `PerformanceAndroidEventProcessor added to processors list`() {
    fixture.initSut()
    val actual =
      fixture.bugtrackingOptions.eventProcessors.firstOrNull { it is PerformanceAndroidEventProcessor }
    assertNotNull(actual)
  }

  @Test
  fun `MainEventProcessor added to processors list and its the 1st`() {
    fixture.initSut()
    val actual = fixture.bugtrackingOptions.eventProcessors.firstOrNull { it is MainEventProcessor }
    assertNotNull(actual)
  }

  @Test
  fun `ScreenshotEventProcessor added to processors list`() {
    fixture.initSut()
    val actual =
      fixture.bugtrackingOptions.eventProcessors.firstOrNull { it is ScreenshotEventProcessor }
    assertNotNull(actual)
  }

  @Test
  fun `ViewHierarchyEventProcessor added to processors list`() {
    fixture.initSut()
    val actual =
      fixture.bugtrackingOptions.eventProcessors.firstOrNull { it is ViewHierarchyEventProcessor }
    assertNotNull(actual)
  }

  @Test
  fun `ApplicationExitInfoProcessor added to processors list`() {
    fixture.initSut()
    val actual =
      fixture.bugtrackingOptions.eventProcessors.firstOrNull { it is ApplicationExitInfoEventProcessor }
    assertNotNull(actual)
  }

  @Test
  fun `envelopesDir should be set at initialization`() {
    fixture.initSut()

    assertTrue(
      fixture.bugtrackingOptions.cacheDirPath?.endsWith(
        "${File.separator}cache${File.separator}bugtracking",
      )!!,
    )
  }

  @Test
  fun `getCacheDir returns bugtracking subfolder`() {
    fixture.initSut()
    assertTrue(
      AndroidOptionsInitializer.getCacheDir(fixture.context)
        .path
        .endsWith("${File.separator}cache${File.separator}bugtracking"),
    )
  }

  @Test
  fun `profilingTracesDirPath should be set at initialization`() {
    fixture.initSut()

    assertTrue(
      fixture.bugtrackingOptions.profilingTracesDirPath?.endsWith(
        "${File.separator}cache${File.separator}bugtracking${File.separator}profiling_traces",
      )!!,
    )
    assertFalse(File(fixture.bugtrackingOptions.profilingTracesDirPath!!).exists())
  }

  @Test
  fun `outboxDir should be set at initialization`() {
    fixture.initSut()

    assertTrue(
      fixture.bugtrackingOptions.outboxPath?.endsWith(
        "${File.separator}cache${File.separator}bugtracking${File.separator}outbox",
      )!!,
    )
  }

  @Test
  fun `init should set context package name as appInclude`() {
    fixture.initSut(useRealContext = true)

    // cant mock PackageInfo, its buggy
    assertTrue(fixture.bugtrackingOptions.inAppIncludes.contains("com.ciplnew.bugtracking.android.core.test"))
  }

  @Test
  fun `init should set release if empty`() {
    fixture.initSut(useRealContext = true)

    // cant mock PackageInfo, its buggy
    assertTrue(fixture.bugtrackingOptions.release!!.startsWith("com.ciplnew.bugtracking.android.core.test@"))
  }

  @Test
  fun `init should not replace options if set on manifest`() {
    fixture.initSut(configureOptions = { release = "release" })

    assertEquals("release", fixture.bugtrackingOptions.release)
  }

  @Test
  fun `init should not set context package name if it starts with android package`() {
    fixture.initSut(configureContext = { whenever(packageName).thenReturn("android.context") })

    assertFalse(fixture.bugtrackingOptions.inAppIncludes.contains("android.context"))
  }

  @Test
  fun `init should set distinct id on start`() {
    fixture.initSut()

    assertNotNull(fixture.bugtrackingOptions.distinctId) { assertTrue(it.isNotEmpty()) }

    val installation = File(fixture.context.filesDir, Installation.INSTALLATION)
    installation.deleteOnExit()
  }

  @Test
  fun `init should set proguard uuid id on start`() {
    fixture.initSut(
      Bundle().apply { putString(ManifestMetadataReader.PROGUARD_UUID, "proguard-uuid") },
      hasAppContext = false,
    )

    assertEquals("proguard-uuid", fixture.bugtrackingOptions.proguardUuid)
  }

  @Test
  fun `init should set Android transport gate`() {
    fixture.initSut()

    assertNotNull(fixture.bugtrackingOptions.transportGate)
    assertTrue(fixture.bugtrackingOptions.transportGate is AndroidTransportGate)
  }

  @Config(sdk = [Build.VERSION_CODES.N])
  @Test
  fun `init on API 25 and lower sets SSLSocketFactory with bundled BugTrack root CAs`() {
    fixture.initSut(configureOptions = { dsn = SAAS_DSN })

    assertIs<BugTrackRootCaSslSocketFactory>(fixture.bugtrackingOptions.sslSocketFactory)
  }

  @Config(sdk = [Build.VERSION_CODES.N])
  @Test
  fun `init on API 25 and lower does not set SSLSocketFactory for self-hosted DSN`() {
    fixture.initSut(configureOptions = { dsn = "https://key@bugtracking.example.com/1" })

    assertNull(fixture.bugtrackingOptions.sslSocketFactory)
  }

  @Config(sdk = [30])
  @Test
  fun `init on API 26 and higher does not set SSLSocketFactory`() {
    fixture.initSut(configureOptions = { dsn = SAAS_DSN })

    assertNull(fixture.bugtrackingOptions.sslSocketFactory)
  }

  @Config(sdk = [Build.VERSION_CODES.N])
  @Test
  fun `init on API 25 and lower keeps user provided SSLSocketFactory`() {
    val sslSocketFactory = mock<javax.net.ssl.SSLSocketFactory>()
    fixture.initSut(
      configureOptions = {
        dsn = SAAS_DSN
        this.sslSocketFactory = sslSocketFactory
      },
    )

    assertEquals(sslSocketFactory, fixture.bugtrackingOptions.sslSocketFactory)
  }

  @Test
  fun `init should set Android continuous profiler`() {
    fixture.initSut()

    assertNotNull(fixture.bugtrackingOptions.transactionProfiler)
    assertEquals(fixture.bugtrackingOptions.transactionProfiler, NoOpTransactionProfiler.getInstance())
    assertTrue(fixture.bugtrackingOptions.continuousProfiler is AndroidContinuousProfiler)
  }

  @Config(sdk = [35])
  @Test
  fun `init on API 35+ sets PerfettoContinuousProfiler when continuous profiling is enabled`() {
    fixture.initSut(configureOptions = { profileSessionSampleRate = 1.0 })
    assertTrue(fixture.bugtrackingOptions.continuousProfiler is PerfettoContinuousProfiler)
  }

  @Config(sdk = [35])
  @Test
  fun `init on API 35+ noops continuous profiler when continuous profiling is disabled`() {
    fixture.initSut()
    assertEquals(NoOpContinuousProfiler.getInstance(), fixture.bugtrackingOptions.continuousProfiler)
  }

  @Config(sdk = [35])
  @Test
  fun `init on API 35+ reports PerfettoContinuousProfiling integration when continuous profiling is enabled`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    fixture.initSut(configureOptions = { profileSessionSampleRate = 1.0 })

    assertTrue(
      BugTrackIntegrationPackageStorage.getInstance()
        .integrations
        .contains("PerfettoContinuousProfiling"),
    )
  }

  @Config(sdk = [35])
  @Test
  fun `init on API 35+ does not report PerfettoContinuousProfiling integration when continuous profiling is disabled`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    fixture.initSut()

    assertFalse(
      BugTrackIntegrationPackageStorage.getInstance()
        .integrations
        .contains("PerfettoContinuousProfiling"),
    )
  }

  @Config(sdk = [33])
  @Test
  fun `init below API 35 does not report PerfettoContinuousProfiling integration`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    fixture.initSut(configureOptions = { isEnableLegacyProfiling = true })

    assertFalse(
      BugTrackIntegrationPackageStorage.getInstance()
        .integrations
        .contains("PerfettoContinuousProfiling"),
    )
  }

  @Config(sdk = [33])
  @Test
  fun `init below API 35 with enableLegacyProfiling true sets AndroidContinuousProfiler`() {
    fixture.initSut(configureOptions = { isEnableLegacyProfiling = true })
    assertTrue(fixture.bugtrackingOptions.continuousProfiler is AndroidContinuousProfiler)
  }

  @Config(sdk = [33])
  @Test
  fun `init below API 35 with enableLegacyProfiling false noops profiler`() {
    fixture.initSut(configureOptions = { isEnableLegacyProfiling = false })
    assertTrue(fixture.bugtrackingOptions.continuousProfiler is NoOpContinuousProfiler)
  }

  @Test
  fun `init with profilesSampleRate should set Android transaction profiler`() {
    fixture.initSut(configureOptions = { profilesSampleRate = 1.0 })

    assertNotNull(fixture.bugtrackingOptions.transactionProfiler)
    assertTrue(fixture.bugtrackingOptions.transactionProfiler is AndroidTransactionProfiler)
    assertEquals(fixture.bugtrackingOptions.continuousProfiler, NoOpContinuousProfiler.getInstance())
  }

  @Test
  fun `init with profilesSampleRate 0 should set Android transaction profiler`() {
    fixture.initSut(configureOptions = { profilesSampleRate = 0.0 })

    assertNotNull(fixture.bugtrackingOptions.transactionProfiler)
    assertTrue(fixture.bugtrackingOptions.transactionProfiler is AndroidTransactionProfiler)
    assertEquals(fixture.bugtrackingOptions.continuousProfiler, NoOpContinuousProfiler.getInstance())
  }

  @Test
  fun `init with profilesSampler should set Android transaction profiler`() {
    fixture.initSut(configureOptions = { profilesSampler = mock() })

    assertNotNull(fixture.bugtrackingOptions.transactionProfiler)
    assertTrue(fixture.bugtrackingOptions.transactionProfiler is AndroidTransactionProfiler)
    assertEquals(fixture.bugtrackingOptions.continuousProfiler, NoOpContinuousProfiler.getInstance())
  }

  @Test
  fun `init with profilesSampleRate and enableLegacyProfiling false noops both profilers`() {
    fixture.initSut(
      configureOptions = {
        profilesSampleRate = 1.0
        isEnableLegacyProfiling = false
      },
    )

    assertEquals(NoOpTransactionProfiler.getInstance(), fixture.bugtrackingOptions.transactionProfiler)
    assertEquals(NoOpContinuousProfiler.getInstance(), fixture.bugtrackingOptions.continuousProfiler)
  }

  @Test
  fun `init with profilesSampler and enableLegacyProfiling false noops both profilers`() {
    fixture.initSut(
      configureOptions = {
        profilesSampler = mock()
        isEnableLegacyProfiling = false
      },
    )

    assertEquals(NoOpTransactionProfiler.getInstance(), fixture.bugtrackingOptions.transactionProfiler)
    assertEquals(NoOpContinuousProfiler.getInstance(), fixture.bugtrackingOptions.continuousProfiler)
  }

  @Test
  fun `init with profilesSampleRate and enableLegacyProfiling false closes app start profiler`() {
    val appStartProfiler = mock<ITransactionProfiler>()
    AppStartMetrics.getInstance().appStartProfiler = appStartProfiler
    fixture.initSut(
      configureOptions = {
        profilesSampleRate = 1.0
        isEnableLegacyProfiling = false
      },
    )

    assertEquals(NoOpTransactionProfiler.getInstance(), fixture.bugtrackingOptions.transactionProfiler)
    verify(appStartProfiler).close()

    // AppStartMetrics should be cleared
    assertNull(AppStartMetrics.getInstance().appStartProfiler)
    assertNull(AppStartMetrics.getInstance().appStartContinuousProfiler)
  }

  @Test
  fun `init reuses transaction profiler of appStartMetrics, if exists`() {
    val appStartProfiler = mock<ITransactionProfiler>()
    AppStartMetrics.getInstance().appStartProfiler = appStartProfiler
    fixture.initSut(configureOptions = { profilesSampler = mock() })

    assertEquals(appStartProfiler, fixture.bugtrackingOptions.transactionProfiler)
    assertEquals(fixture.bugtrackingOptions.continuousProfiler, NoOpContinuousProfiler.getInstance())

    // AppStartMetrics should be cleared
    assertNull(AppStartMetrics.getInstance().appStartProfiler)
    assertNull(AppStartMetrics.getInstance().appStartContinuousProfiler)
  }

  @Test
  fun `init reuses continuous profiler of appStartMetrics, if exists`() {
    val appStartContinuousProfiler = mock<IContinuousProfiler>()
    AppStartMetrics.getInstance().appStartContinuousProfiler = appStartContinuousProfiler
    fixture.initSut()

    assertEquals(fixture.bugtrackingOptions.transactionProfiler, NoOpTransactionProfiler.getInstance())
    assertEquals(appStartContinuousProfiler, fixture.bugtrackingOptions.continuousProfiler)

    // AppStartMetrics should be cleared
    assertNull(AppStartMetrics.getInstance().appStartProfiler)
    assertNull(AppStartMetrics.getInstance().appStartContinuousProfiler)
  }

  @Test
  fun `init starts performance collector if continuous profiler of appStartMetrics is running`() {
    val appStartContinuousProfiler = mock<IContinuousProfiler>()
    val mockPerformanceCollector = mock<CompositePerformanceCollector>()
    val chunkId = BugTrackId()
    whenever(appStartContinuousProfiler.isRunning()).thenReturn(true)
    whenever(appStartContinuousProfiler.chunkId).thenReturn(chunkId)

    AppStartMetrics.getInstance().appStartContinuousProfiler = appStartContinuousProfiler
    fixture.initSut(configureOptions = { compositePerformanceCollector = mockPerformanceCollector })

    verify(mockPerformanceCollector).start(eq(chunkId.toString()))
  }

  @Test
  fun `init does not start performance collector if transaction profiler of appStartMetrics is running`() {
    val appStartTransactionProfiler = mock<ITransactionProfiler>()
    val mockPerformanceCollector = mock<CompositePerformanceCollector>()
    whenever(appStartTransactionProfiler.isRunning()).thenReturn(true)

    AppStartMetrics.getInstance().appStartProfiler = appStartTransactionProfiler
    fixture.initSut(configureOptions = { compositePerformanceCollector = mockPerformanceCollector })

    verify(mockPerformanceCollector, never()).start(any<String>())
    verify(mockPerformanceCollector, never()).start(any<ITransaction>())
  }

  @Test
  fun `init with transaction profiling closes continuous profiler of appStartMetrics`() {
    val appStartContinuousProfiler = mock<IContinuousProfiler>()
    AppStartMetrics.getInstance().appStartContinuousProfiler = appStartContinuousProfiler
    fixture.initSut(configureOptions = { profilesSampler = mock() })

    assertNotNull(fixture.bugtrackingOptions.transactionProfiler)
    assertNotEquals(
      NoOpTransactionProfiler.getInstance(),
      fixture.bugtrackingOptions.transactionProfiler,
    )
    assertEquals(fixture.bugtrackingOptions.continuousProfiler, NoOpContinuousProfiler.getInstance())

    // app start profiler is closed, because it will never be used
    verify(appStartContinuousProfiler).close(eq(true))

    // AppStartMetrics should be cleared
    assertNull(AppStartMetrics.getInstance().appStartProfiler)
    assertNull(AppStartMetrics.getInstance().appStartContinuousProfiler)
  }

  @Test
  fun `init with continuous profiling closes transaction profiler of appStartMetrics`() {
    val appStartProfiler = mock<ITransactionProfiler>()
    AppStartMetrics.getInstance().appStartProfiler = appStartProfiler
    fixture.initSut()

    assertEquals(NoOpTransactionProfiler.getInstance(), fixture.bugtrackingOptions.transactionProfiler)
    assertNotNull(fixture.bugtrackingOptions.continuousProfiler)
    assertNotEquals(NoOpContinuousProfiler.getInstance(), fixture.bugtrackingOptions.continuousProfiler)

    // app start profiler is closed, because it will never be used
    verify(appStartProfiler).close()

    // AppStartMetrics should be cleared
    assertNull(AppStartMetrics.getInstance().appStartProfiler)
    assertNull(AppStartMetrics.getInstance().appStartContinuousProfiler)
  }

  @Test
  fun `NdkIntegration will load BugTrackNdk class and add to the integration list`() {
    fixture.initSutWithClassLoader(
      classesToLoad = listOfNotNull(NdkIntegration.BUGTRACK_NDK_CLASS_NAME),
    )

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is NdkIntegration }
    assertNotNull((actual as NdkIntegration).bugtrackingNdkClass)
  }

  @Test
  fun `NdkIntegration prefers the outproc backend class`() {
    fixture.initSutWithClassLoader(
      classesToLoad = listOfNotNull(NdkIntegration.BUGTRACK_NDK_CLASS_NAME),
      loadedClasses = mapOf(NdkIntegration.BUGTRACK_NDK_OUTPROC_CLASS_NAME to Any::class.java),
    )

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is NdkIntegration }
    assertEquals(Any::class.java, (actual as NdkIntegration).bugtrackingNdkClass)
  }

  @Test
  fun `NdkIntegration won't be enabled, if class not found`() {
    fixture.initSutWithClassLoader(classesToLoad = emptyList())

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is NdkIntegration }
    assertNull((actual as NdkIntegration).bugtrackingNdkClass)
  }

  @Test
  fun `AnrIntegration added to integration list`() {
    fixture.initSut()

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is AnrIntegration }
    assertNotNull(actual)
  }

  @Test
  fun `AnrWarningListenerIntegration added to integrations list for API 37 and above`() {
    val options = BugTrackAndroidOptions()
    val buildInfo = mock<BuildInfoProvider>()
    whenever(buildInfo.sdkInfoVersion).thenReturn(37)
    val loadClass = LoadClass()
    val activityFramesTracker = ActivityFramesTracker(loadClass, options)

    AndroidOptionsInitializer.installDefaultIntegrations(
      fixture.context,
      options,
      buildInfo,
      loadClass,
      activityFramesTracker,
      false,
      false,
      false,
      false,
    )

    val integration = options.integrations.firstOrNull { it is AnrWarningListenerIntegration }

    assertNotNull(integration)
  }

  @Test
  fun `AnrWarningListenerIntegration not added to integrations list below API 37`() {
    val options = BugTrackAndroidOptions()
    val buildInfo = mock<BuildInfoProvider>()
    whenever(buildInfo.sdkInfoVersion).thenReturn(36)
    val loadClass = LoadClass()
    val activityFramesTracker = ActivityFramesTracker(loadClass, options)

    AndroidOptionsInitializer.installDefaultIntegrations(
      fixture.context,
      options,
      buildInfo,
      loadClass,
      activityFramesTracker,
      false,
      false,
      false,
      false,
    )

    val integration = options.integrations.firstOrNull { it is AnrWarningListenerIntegration }

    assertNull(integration)
  }

  @Test
  fun `AnrIntegration is added after AppLifecycleIntegration`() {
    fixture.initSut()

    val appLifecycleIndex =
      fixture.bugtrackingOptions.integrations.indexOfFirst { it is AppLifecycleIntegration }
    val anrIndex = fixture.bugtrackingOptions.integrations.indexOfFirst { it is AnrIntegration }
    assertTrue { appLifecycleIndex < anrIndex }
  }

  @Test
  fun `HangManager is created and stored in the options`() {
    fixture.initSut()

    val manager = fixture.bugtrackingOptions.hangManager
    assertThat(manager).isNotNull()
    assertThat(manager!!.getProperty<Any>("appStateProvider"))
      .isSameInstanceAs(AppState.getInstance())
    assertThat(manager.getProperty<Any>("ticker"))
      .isSameInstanceAs(JavaMonotonicTicker.getInstance())
    assertThat(manager.getProperty<Any>("epochClock"))
      .isSameInstanceAs(fixture.bugtrackingOptions.epochClock)
    assertThat(manager.getProperty<Long>("pollingIntervalMs"))
      .isEqualTo(HangManager.DEFAULT_POLLING_INTERVAL_MS)
    assertThat(manager.getProperty<Long>("maxRecordingTimeMs"))
      .isEqualTo(HangManager.DEFAULT_MAX_RECORDING_TIME_MS)
    assertThat(manager.getProperty<Any>("executorFactory"))
      .isSameInstanceAs(HangManager.DEFAULT_EXECUTOR_FACTORY)
  }

  @Test
  fun `HangManager signal is a ThreadHangSignal with the AndroidDebugManager`() {
    fixture.initSut()

    val signal = fixture.bugtrackingOptions.hangManager!!.getProperty<HangSignal>("signal")
    assertThat(signal).isInstanceOf(ThreadHangSignal::class.java)
    assertThat(signal.getProperty<Any>("debugManager"))
      .isSameInstanceAs(fixture.bugtrackingOptions.debugManager)
    assertThat(fixture.bugtrackingOptions.debugManager).isInstanceOf(AndroidDebugManager::class.java)
    assertThat(signal.getProperty<Long>("suspiciousThresholdMs"))
      .isEqualTo(HangManager.DEFAULT_SUSPICIOUS_THRESHOLD_MS)
  }

  @Test
  fun `HangManager signal uses a debug manager that is already set`() {
    val debugManager = IDebugManager { false }
    fixture.bugtrackingOptions.debugManager = debugManager

    fixture.initSut()

    val signal = fixture.bugtrackingOptions.hangManager!!.getProperty<HangSignal>("signal")
    assertThat(signal.getProperty<Any>("debugManager")).isSameInstanceAs(debugManager)
  }

  @Test
  fun `HangManager collector samples the main thread into the ANR profile store`() {
    fixture.initSut()

    val setup =
      fixture.bugtrackingOptions.hangManager!!
        .getProperty<List<HangCollectorSetup<*>>>("collectors")
        .single()
    val collector = setup.getProperty<HangDataCollector<*>>("collector")
    assertThat(collector).isInstanceOf(ThreadSampleCollector::class.java)
    assertThat(collector.getProperty<Thread>("thread"))
      .isSameInstanceAs(Looper.getMainLooper().thread)
    val store = setup.getProperty<Any>("store")
    assertThat(store).isInstanceOf(AnrProfileStore::class.java)
    assertThat(store.getProperty<Any>("options")).isSameInstanceAs(fixture.bugtrackingOptions)
  }

  @Test
  fun `HangManager writes the main thread samples into the record as stack traces`() {
    fixture.initSut()
    val setup =
      fixture.bugtrackingOptions.hangManager!!
        .getProperty<List<HangCollectorSetup<*>>>("collectors")
        .single()
    val writer = setup.getProperty<HangRecordWriter<AnrStackTrace>>("writer")
    val stackTrace = AnrStackTrace(1, emptyArray())
    val builder = HangRecord.Builder()

    writer.write(stackTrace, builder)

    assertThat(builder.build().stackTraces).containsExactly(stackTrace)
  }

  @Test
  fun `HangManager that is already set is kept`() {
    val existing = mock<HangManager>()
    fixture.bugtrackingOptions.hangManager = existing

    fixture.initSut()

    assertThat(fixture.bugtrackingOptions.hangManager).isSameInstanceAs(existing)
  }

  @Test
  fun `HangManager is not created when cacheDirPath is null`() {
    fixture.initSut(configureOptions = { cacheDirPath = null })

    assertThat(fixture.bugtrackingOptions.hangManager).isNull()
  }

  @Test
  fun `EnvelopeFileObserverIntegration added to integration list`() {
    fixture.initSut()

    val actual =
      fixture.bugtrackingOptions.integrations.firstOrNull { it is EnvelopeFileObserverIntegration }
    assertNotNull(actual)
  }

  @Test
  fun `SendCachedEnvelopeIntegration added to integration list`() {
    fixture.initSut()

    val actual =
      fixture.bugtrackingOptions.integrations.firstOrNull { it is SendCachedEnvelopeIntegration }
    assertNotNull(actual)
  }

  @Test
  fun `outbox SendCachedEnvelopeIntegration does not block on startup crash marker`() {
    fixture.initSut(
      configureOptions = {
        isDebug = true
        setLogger(fixture.logger)
        startupCrashFlushTimeoutMillis = 100
      },
    )
    val outboxDir = File(fixture.bugtrackingOptions.outboxPath!!)
    outboxDir.mkdirs()
    File(outboxDir, EnvelopeCache.STARTUP_CRASH_MARKER_FILE).createNewFile()

    val sendIntegrations =
      fixture.bugtrackingOptions.integrations.filterIsInstance<SendCachedEnvelopeIntegration>()
    assertThat(sendIntegrations).hasSize(2)

    val services =
      InternalServices.builder().executorService(DeferredExecutorService()).buildForTest()
    val scopes = mock<IScopes>()

    // Register outbox integration while the startup crash marker exists and the executor does not
    // run submitted tasks; if outbox blocked on the marker it would log and hit the flush timeout.
    sendIntegrations[1].register(scopes, fixture.bugtrackingOptions, services)

    verify(fixture.logger, never())
      .log(eq(BugTrackLevel.DEBUG), eq("Startup Crash marker exists, blocking flush."))
    verify(fixture.logger, never())
      .log(eq(BugTrackLevel.DEBUG), eq("Synchronous send timed out, continuing in the background."))
  }

  @Test
  fun `When given Context returns a non null ApplicationContext, uses it`() {
    fixture.initSut()

    assertNotNull(fixture.mockContext)
  }

  @Test
  fun `When given Context returns a null ApplicationContext is null, keep given Context`() {
    fixture.initSut(hasAppContext = false)

    assertNotNull(fixture.mockContext)
  }

  @Test
  fun `When given Context is not an Application class, do not add ActivityLifecycleIntegration`() {
    fixture.initSut(hasAppContext = false)

    val actual =
      fixture.bugtrackingOptions.integrations.firstOrNull { it is ActivityLifecycleIntegration }
    assertNull(actual)
  }

  @Test
  fun `When given Context is not an Application class, do not add ActivityBreadcrumbsIntegration`() {
    fixture.initSut(hasAppContext = false)

    val actual =
      fixture.bugtrackingOptions.integrations.firstOrNull { it is ActivityBreadcrumbsIntegration }
    assertNull(actual)
  }

  @Test
  fun `When given Context is not an Application class, do not add UserInteractionIntegration`() {
    fixture.initSut(hasAppContext = false)

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is UserInteractionIntegration }
    assertNull(actual)
  }

  @Test
  fun `FragmentLifecycleIntegration added to the integration list if available on classpath`() {
    fixture.initSutWithClassLoader(isFragmentAvailable = true)

    val actual =
      fixture.bugtrackingOptions.integrations.firstOrNull { it is FragmentLifecycleIntegration }
    assertNotNull(actual)
  }

  @Test
  fun `FragmentLifecycleIntegration won't be enabled, it throws class not found`() {
    fixture.initSutWithClassLoader(isFragmentAvailable = false)

    val actual =
      fixture.bugtrackingOptions.integrations.firstOrNull { it is FragmentLifecycleIntegration }
    assertNull(actual)
  }

  @Test
  fun `BugTrackTimberIntegration added to the integration list if available on classpath`() {
    fixture.initSutWithClassLoader(isTimberAvailable = true)

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is BugTrackTimberIntegration }
    assertNotNull(actual)
  }

  @Test
  fun `BugTrackTimberIntegration won't be enabled, it throws class not found`() {
    fixture.initSutWithClassLoader(isTimberAvailable = false)

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is BugTrackTimberIntegration }
    assertNull(actual)
  }

  @Test
  fun `ReplayIntegration added to the integration list if available on classpath`() {
    fixture.initSutWithClassLoader(isReplayAvailable = true)

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is ReplayIntegration }
    assertNotNull(actual)
  }

  @Test
  fun `ReplayIntegration set as ReplayController if available on classpath`() {
    fixture.initSutWithClassLoader(isReplayAvailable = true)

    assertTrue(fixture.bugtrackingOptions.replayController is ReplayIntegration)
  }

  @Test
  fun `ReplayIntegration won't be enabled, it throws class not found`() {
    fixture.initSutWithClassLoader(isReplayAvailable = false)

    val actual = fixture.bugtrackingOptions.integrations.firstOrNull { it is ReplayIntegration }
    assertNull(actual)
  }

  @Test
  fun `AndroidEnvelopeCache is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.envelopeDiskCache is AndroidEnvelopeCache }
  }

  @Test
  fun `When Activity Frames Tracking is enabled, the Activity Frames Tracker should be unavailable`() {
    fixture.initSut(
      hasAppContext = true,
      useRealContext = true,
      configureOptions = { isEnableFramesTracking = true },
    )

    val activityLifeCycleIntegration =
      fixture.bugtrackingOptions.integrations.first { it is ActivityLifecycleIntegration }

    assertFalse(
      (activityLifeCycleIntegration as ActivityLifecycleIntegration)
        .activityFramesTracker
        .isFrameMetricsAggregatorAvailable,
    )
  }

  @Test
  fun `When Activity Frames Tracking is enabled, the Activity Frames Tracker should be available if perfv2 is false`() {
    fixture.initSut(
      hasAppContext = true,
      useRealContext = true,
      configureOptions = {
        isEnablePerformanceV2 = false
        isEnableFramesTracking = true
      },
    )

    val activityLifeCycleIntegration =
      fixture.bugtrackingOptions.integrations.first { it is ActivityLifecycleIntegration }

    assertTrue(
      (activityLifeCycleIntegration as ActivityLifecycleIntegration)
        .activityFramesTracker
        .isFrameMetricsAggregatorAvailable,
    )
  }

  @Test
  fun `When Frames Tracking is disabled, the Activity Frames Tracker should not be available`() {
    fixture.initSut(
      hasAppContext = true,
      useRealContext = true,
      configureOptions = { isEnableFramesTracking = false },
    )

    val activityLifeCycleIntegration =
      fixture.bugtrackingOptions.integrations.first { it is ActivityLifecycleIntegration }

    assertFalse(
      (activityLifeCycleIntegration as ActivityLifecycleIntegration)
        .activityFramesTracker
        .isFrameMetricsAggregatorAvailable,
    )
  }

  @Test
  fun `When Frames Tracking is initially disabled, but enabled via configureOptions it should be unavailable`() {
    fixture.bugtrackingOptions.isEnableFramesTracking = false
    fixture.initSut(
      hasAppContext = true,
      useRealContext = true,
      configureOptions = { isEnableFramesTracking = true },
    )

    val activityLifeCycleIntegration =
      fixture.bugtrackingOptions.integrations.first { it is ActivityLifecycleIntegration }

    assertFalse(
      (activityLifeCycleIntegration as ActivityLifecycleIntegration)
        .activityFramesTracker
        .isFrameMetricsAggregatorAvailable,
    )
  }

  @Test
  fun `When Frames Tracking is initially disabled, but enabled via configureOptions it should be available if perfv2 is false`() {
    fixture.bugtrackingOptions.isEnableFramesTracking = false
    fixture.initSut(
      hasAppContext = true,
      useRealContext = true,
      configureOptions = {
        isEnablePerformanceV2 = false
        isEnableFramesTracking = true
      },
    )

    val activityLifeCycleIntegration =
      fixture.bugtrackingOptions.integrations.first { it is ActivityLifecycleIntegration }

    assertTrue(
      (activityLifeCycleIntegration as ActivityLifecycleIntegration)
        .activityFramesTracker
        .isFrameMetricsAggregatorAvailable,
    )
  }

  @Test
  fun `AssetsModulesLoader is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.modulesLoader is AssetsModulesLoader }
  }

  @Test
  fun `AndroidThreadChecker is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.threadChecker is AndroidThreadChecker }
  }

  @Test
  fun `AndroidDebugManager is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.debugManager is AndroidDebugManager }
  }

  @Test
  fun `AndroidSocketTagger is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.socketTagger is AndroidSocketTagger }
  }

  @Test
  fun `AndroidLoggerBatchProcessorFactory is set to options`() {
    fixture.initSut()

    assertTrue {
      fixture.bugtrackingOptions.logs.loggerBatchProcessorFactory is AndroidLoggerBatchProcessorFactory
    }
  }

  @Test
  fun `does not install ComposeGestureTargetLocator, if bugtracking-compose is not available`() {
    fixture.initSutWithClassLoader()

    assertTrue { fixture.bugtrackingOptions.gestureTargetLocators.size == 1 }
    assertTrue { fixture.bugtrackingOptions.gestureTargetLocators[0] is AndroidViewGestureTargetLocator }
  }

  @Test
  fun `installs ComposeGestureTargetLocator, if bugtracking-compose is available`() {
    fixture.initSutWithClassLoader(
      classesToLoad =
        listOf(
          AndroidOptionsInitializer.COMPOSE_CLASS_NAME,
          AndroidOptionsInitializer.BUGTRACK_COMPOSE_GESTURE_INTEGRATION_CLASS_NAME,
        ),
    )

    assertTrue { fixture.bugtrackingOptions.gestureTargetLocators.size == 2 }
    assertTrue { fixture.bugtrackingOptions.gestureTargetLocators[0] is AndroidViewGestureTargetLocator }
    assertTrue { fixture.bugtrackingOptions.gestureTargetLocators[1] is ComposeGestureTargetLocator }
  }

  @Test
  fun `AndroidMemoryCollector is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.performanceCollectors.any { it is AndroidMemoryCollector } }
  }

  @Test
  fun `AndroidCpuCollector is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.performanceCollectors.any { it is AndroidCpuCollector } }
  }

  @Test
  fun `DefaultCompositePerformanceCollector is set to options`() {
    fixture.initSut()

    assertIs<DefaultCompositePerformanceCollector>(
      fixture.bugtrackingOptions.compositePerformanceCollector,
    )
  }

  @Test
  fun `PersistingScopeObserver is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.scopeObservers.any { it is PersistingScopeObserver } }
  }

  @Test
  fun `PersistingOptionsObserver is set to options`() {
    fixture.initSut()

    assertTrue { fixture.bugtrackingOptions.optionsObservers.any { it is PersistingOptionsObserver } }
  }

  @Test
  fun `options cache generation observer is set when app update time is valid`() {
    val buildInfo = mock<BuildInfoProvider>()
    whenever(buildInfo.sdkInfoVersion).thenReturn(Build.VERSION_CODES.LOLLIPOP)
    ContextUtils.getPackageInfo(fixture.context, buildInfo)!!.lastUpdateTime = 1_000L

    fixture.initSut(useRealContext = true)

    assertTrue {
      fixture.bugtrackingOptions.optionsObservers.any {
        it is PersistingOptionsCacheGenerationObserver
      }
    }
  }

  @Test
  fun `when cacheDir is not set, persisting observers are not set to options`() {
    fixture.initSut(configureOptions = { cacheDirPath = null })

    assertFalse(fixture.bugtrackingOptions.optionsObservers.any { it is PersistingOptionsObserver })
    assertFalse(fixture.bugtrackingOptions.scopeObservers.any { it is PersistingScopeObserver })
  }

  @Test
  fun `installDefaultIntegrations does not evaluate cacheDir or outboxPath when called`() {
    val mockOptions = spy(fixture.bugtrackingOptions)
    AndroidOptionsInitializer.installDefaultIntegrations(
      fixture.context,
      mockOptions,
      mock(),
      mock(),
      mock(),
      false,
      false,
      false,
      false,
    )
    verify(mockOptions, never()).outboxPath
    verify(mockOptions, never()).cacheDirPath
  }

  @Config(sdk = [30])
  @Test
  fun `AnrV2Integration added to integrations list for API 30 and above`() {
    fixture.initSut(useRealContext = true)

    val anrv2Integration = fixture.bugtrackingOptions.integrations.firstOrNull { it is AnrV2Integration }
    assertNotNull(anrv2Integration)

    val anrv1Integration = fixture.bugtrackingOptions.integrations.firstOrNull { it is AnrIntegration }
    assertNull(anrv1Integration)
  }

  @Config(sdk = [30])
  @Test
  fun `NonFatalAnrIntegration added to integrations list for API 30 and above`() {
    fixture.initSut(useRealContext = true)

    assertNotNull(fixture.bugtrackingOptions.integrations.firstOrNull { it is NonFatalAnrIntegration })
  }

  @Config(sdk = [29])
  @Test
  fun `NonFatalAnrIntegration not added to integrations list below API 30`() {
    fixture.initSut(useRealContext = true)

    assertNull(fixture.bugtrackingOptions.integrations.firstOrNull { it is NonFatalAnrIntegration })
  }

  @Test
  fun `MemoryLimiterIntegration added to integrations list for API 37 and above`() {
    val options = BugTrackAndroidOptions()
    val buildInfo = mock<BuildInfoProvider>()
    whenever(buildInfo.sdkInfoVersion).thenReturn(37)
    val loadClass = LoadClass()
    val activityFramesTracker = ActivityFramesTracker(loadClass, options)

    AndroidOptionsInitializer.installDefaultIntegrations(
      fixture.context,
      options,
      buildInfo,
      loadClass,
      activityFramesTracker,
      false,
      false,
      false,
      false,
    )

    val integration = options.integrations.firstOrNull { it is MemoryLimiterIntegration }

    assertNotNull(integration)
  }

  @Test
  fun `MemoryLimiterIntegration not added to integrations list below API 37`() {
    val options = BugTrackAndroidOptions()
    val buildInfo = mock<BuildInfoProvider>()
    whenever(buildInfo.sdkInfoVersion).thenReturn(36)
    val loadClass = LoadClass()
    val activityFramesTracker = ActivityFramesTracker(loadClass, options)

    AndroidOptionsInitializer.installDefaultIntegrations(
      fixture.context,
      options,
      buildInfo,
      loadClass,
      activityFramesTracker,
      false,
      false,
      false,
      false,
    )

    val integration = options.integrations.firstOrNull { it is MemoryLimiterIntegration }

    assertNull(integration)
  }

  @Test
  fun `AndroidUserFeedbackFormHandler is set as feedback form handler`() {
    fixture.initSut()
    assertIs<AndroidUserFeedbackFormHandler>(fixture.bugtrackingOptions.feedbackOptions.formHandler)
  }

  @Test
  fun `PersistingScopeObserver is no-op, if scope persistence is disabled`() {
    fixture.initSut(configureOptions = { isEnableScopePersistence = false })

    fixture.bugtrackingOptions.findPersistingScopeObserver()?.setTags(mapOf("key" to "value"))
    assertFalse(
      File(
          AndroidOptionsInitializer.getCacheDir(fixture.context),
          PersistingScopeObserver.SCOPE_CACHE,
        )
        .exists(),
    )
  }

  @Test
  fun `user options have precedence over defaults`() {
    fixture.initSut(
      configureOptions = {
        setTransportGate(mock<ITransportGate>())
        setEnvelopeDiskCache(mock<IEnvelopeCache>())
        connectionStatusProvider = mock<IConnectionStatusProvider>()
        setModulesLoader(mock<IModulesLoader>())
        setDebugMetaLoader(mock<IDebugMetaLoader>())
        threadChecker = mock<IThreadChecker>()
        setSocketTagger(mock<ISocketTagger>())
        compositePerformanceCollector = mock<CompositePerformanceCollector>()
      },
    )

    assertFalse { fixture.bugtrackingOptions.transportGate is AndroidTransportGate }
    assertFalse { fixture.bugtrackingOptions.envelopeDiskCache is AndroidEnvelopeCache }
    assertFalse {
      fixture.bugtrackingOptions.connectionStatusProvider is AndroidConnectionStatusProvider
    }
    assertFalse { fixture.bugtrackingOptions.modulesLoader is AssetsModulesLoader }
    assertFalse { fixture.bugtrackingOptions.debugMetaLoader is AssetsDebugMetaLoader }
    assertFalse { fixture.bugtrackingOptions.threadChecker is AndroidThreadChecker }
    assertFalse { fixture.bugtrackingOptions.socketTagger is AndroidSocketTagger }
    assertFalse {
      fixture.bugtrackingOptions.compositePerformanceCollector is DefaultCompositePerformanceCollector
    }
  }
}
