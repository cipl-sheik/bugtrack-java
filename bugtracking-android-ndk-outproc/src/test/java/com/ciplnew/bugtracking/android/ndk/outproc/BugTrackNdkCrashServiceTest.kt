package com.ciplnew.bugtracking.android.ndk.outproc

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.DateUtils
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.android.core.BugTrackAndroidOptions
import com.ciplnew.bugtracking.android.core.cache.AndroidEnvelopeCache
import com.ciplnew.bugtracking.ndk.NdkOptions
import com.ciplnew.bugtracking.ndk.BugTrackNdk.CrashDaemon
import com.ciplnew.bugtracking.test.DeferredExecutorService
import java.io.File
import java.io.InputStream
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlin.test.assertFailsWith
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31], shadows = [BugTrackShadowParcelFileDescriptor::class])
class BugTrackNdkCrashServiceTest {
  private val app = RuntimeEnvironment.getApplication()
  private val component = ComponentName(app, BugTrackNdkCrashService::class.java)
  private val options =
    BugTrackAndroidOptions().apply {
      dsn = "https://key@bugtracking.io/proj"
      cacheDirPath = app.cacheDir.absolutePath
    }

  @Test
  fun `binds without starting the service`() {
    configure(true)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use {
      val connection = BugTrackNdkCrashService.start(app, options)

      assertThat(connection).isNotNull()
      assertThat(shadowOf(app).boundServiceConnections).containsExactly(connection)
      assertThat(shadowOf(app).unboundServiceConnections).isEmpty()
      // robolectric records the bind intent as started, a startService call would add another
      assertThat(shadowOf(app).allStartedServices).hasSize(1)
    }
  }

  @Test
  fun `stays bound when the service does not configure`() {
    configure(false)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use {
      val connection = BugTrackNdkCrashService.start(app, options)

      assertThat(connection).isNotNull()
      assertThat(shadowOf(app).boundServiceConnections).containsExactly(connection)
      assertThat(shadowOf(app).unboundServiceConnections).isEmpty()
    }
  }

  @Test
  fun `starts before the service connects`() {
    val context = UnconnectedContext()
    options.timerExecutorService = DeferredExecutorService()
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      val connection = BugTrackNdkCrashService.start(context, options)

      assertThat(connection).isNotNull()
      assertThat(context.connections).containsExactly(connection)
      native.verify { com.ciplnew.bugtracking.ndk.BugTrackNdk.initCrashDaemon(any(), any(), any(), any()) }
    }
  }

  @Test
  fun `reattaches a service that connects after the timeout`() {
    val binder = configure(true)
    val context = UnconnectedContext()
    val executor = DeferredExecutorService()
    options.timerExecutorService = executor
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      native.`when`<Int> { com.ciplnew.bugtracking.ndk.BugTrackNdk.dupCrashShmFd() }.thenReturn(42)
      native
        .`when`<Boolean> { com.ciplnew.bugtracking.ndk.BugTrackNdk.reattachCrashDaemon(any(), any(), any()) }
        .thenReturn(true)
      val connection = BugTrackNdkCrashService.start(context, options)!!

      executor.runAll()
      connection.onServiceConnected(component, binder)

      assertThat(binder.transactions).isEqualTo(1)
      native.verify { com.ciplnew.bugtracking.ndk.BugTrackNdk.reattachCrashDaemon(any(), any(), any()) }
    }
  }

  @Test
  fun `does not bind without the native libraries`() {
    configure(true)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      native
        .`when`<Any> { com.ciplnew.bugtracking.ndk.BugTrackNdk.loadNativeLibraries() }
        .thenThrow(UnsatisfiedLinkError())

      assertFailsWith<UnsatisfiedLinkError> { BugTrackNdkCrashService.start(app, options) }

      assertThat(shadowOf(app).boundServiceConnections).isEmpty()
      assertThat(shadowOf(app).unboundServiceConnections).isEmpty()
    }
  }

  @Test
  fun `close unbinds the service`() {
    configure(true)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use {
      BugTrackNdkOutproc.init(app, options)
      val connection = shadowOf(app).boundServiceConnections.single()

      BugTrackNdkOutproc.close()

      assertThat(shadowOf(app).boundServiceConnections).isEmpty()
      assertThat(shadowOf(app).unboundServiceConnections).containsExactly(connection)
    }
  }

  @Test
  fun `close releases the service ends before the service connects`() {
    val binder = configure(true)
    val context = UnconnectedContext()
    options.timerExecutorService = DeferredExecutorService()
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      native.`when`<Int> { com.ciplnew.bugtracking.ndk.BugTrackNdk.dupCrashShmFd() }.thenReturn(-1)
      val connection = BugTrackNdkCrashService.start(context, options)!!

      connection.close()
      connection.onServiceConnected(component, binder)

      assertThat(binder.transactions).isEqualTo(0)
    }
  }

  @Test
  fun `init unbinds when native init fails`() {
    configure(true)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      native
        .`when`<Any> { com.ciplnew.bugtracking.ndk.BugTrackNdk.init(any<NdkOptions>()) }
        .thenThrow(UnsatisfiedLinkError())

      assertFailsWith<UnsatisfiedLinkError> { BugTrackNdkOutproc.init(app, options) }

      assertThat(shadowOf(app).boundServiceConnections).isEmpty()
      assertThat(shadowOf(app).unboundServiceConnections).hasSize(1)
    }
  }

  @Test
  fun `init fails when the service does not bind`() {
    shadowOf(app).declareComponentUnbindable(component)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      assertFailsWith<IllegalStateException> { BugTrackNdkOutproc.init(app, options) }

      native.verify({ com.ciplnew.bugtracking.ndk.BugTrackNdk.init(any<NdkOptions>()) }, never())
    }
  }

  @Test
  fun `reattaches when the restarted service connects again`() {
    val binder = configure(true)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      native.`when`<Int> { com.ciplnew.bugtracking.ndk.BugTrackNdk.dupCrashShmFd() }.thenReturn(42)
      native
        .`when`<Boolean> { com.ciplnew.bugtracking.ndk.BugTrackNdk.reattachCrashDaemon(any(), any(), any()) }
        .thenReturn(true)
      val connection = BugTrackNdkCrashService.start(app, options)!!

      connection.onServiceDisconnected(component)
      connection.onServiceConnected(component, binder)

      assertThat(binder.transactions).isEqualTo(2)
      native.verify { com.ciplnew.bugtracking.ndk.BugTrackNdk.reattachCrashDaemon(any(), any(), any()) }
    }
  }

  @Test
  fun `does not reattach without a crash IPC`() {
    val binder = configure(true)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      native.`when`<Int> { com.ciplnew.bugtracking.ndk.BugTrackNdk.dupCrashShmFd() }.thenReturn(-1)
      val connection = BugTrackNdkCrashService.start(app, options)!!

      connection.onServiceConnected(component, binder)

      assertThat(binder.transactions).isEqualTo(1)
      native.verify(
        { com.ciplnew.bugtracking.ndk.BugTrackNdk.reattachCrashDaemon(any(), any(), any()) },
        never(),
      )
    }
  }

  @Test
  fun `binds again when the binding died`() {
    configure(true)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use {
      val connection = BugTrackNdkCrashService.start(app, options)!!

      connection.onBindingDied(component)

      assertThat(shadowOf(app).boundServiceConnections).containsExactly(connection)
      // robolectric records each bind intent as started
      assertThat(shadowOf(app).allStartedServices).hasSize(2)
    }
  }

  @Test
  fun `binds again when the binding of a late service died`() {
    val binder = configure(true)
    val context = UnconnectedContext()
    val executor = DeferredExecutorService()
    options.timerExecutorService = executor
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      native.`when`<Int> { com.ciplnew.bugtracking.ndk.BugTrackNdk.dupCrashShmFd() }.thenReturn(42)
      native
        .`when`<Boolean> { com.ciplnew.bugtracking.ndk.BugTrackNdk.reattachCrashDaemon(any(), any(), any()) }
        .thenReturn(true)
      val connection = BugTrackNdkCrashService.start(context, options)!!
      executor.runAll()
      connection.onServiceConnected(component, binder)

      connection.onBindingDied(component)

      assertThat(context.connections).containsExactly(connection, connection)
    }
  }

  @Test
  fun `init fails without shared memory`() {
    configure(true)
    Mockito.mockStatic(com.ciplnew.bugtracking.ndk.BugTrackNdk::class.java).use { native ->
      native.`when`<Int> { com.ciplnew.bugtracking.ndk.BugTrackNdk.createCrashShm(any<String>()) }.thenReturn(-1)

      assertFailsWith<IllegalStateException> { BugTrackNdkOutproc.init(app, options) }

      assertThat(shadowOf(app).boundServiceConnections).isEmpty()
      native.verify({ com.ciplnew.bugtracking.ndk.BugTrackNdk.init(any<NdkOptions>()) }, never())
    }
  }

  @Test
  fun `matches the exit info of the app pid`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    addExitInfo(service, pid = 1, timestamp = 2000)
    addExitInfo(service, pid = 2, timestamp = 1000)

    assertThat(service.findMatchingExitInfo(options, Date(2000), 2)?.pid).isEqualTo(2)
  }

  @Test
  fun `ignores exit infos of other pids`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    addExitInfo(service, pid = 1, timestamp = 1000)

    assertThat(service.findMatchingExitInfo(options, Date(1000), 2)).isNull()
  }

  @Test
  @Config(instrumentedPackages = ["com.ciplnew.bugtracking.ndk"], shadows = [BlockingCrashDaemonShadow::class])
  fun `starts a daemon for a relaunched app while the previous one finishes`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    try {
      configureDaemon(service, pid = 1, fd = 10)
      assertThat(BlockingCrashDaemonShadow.daemons.poll(5, TimeUnit.SECONDS))
        .isEqualTo(listOf(1, 10, 11, 12, 13))

      configureDaemon(service, pid = 2, fd = 20)
      assertThat(BlockingCrashDaemonShadow.daemons.poll(5, TimeUnit.SECONDS))
        .isEqualTo(listOf(2, 20, 21, 22, 23))
    } finally {
      BlockingCrashDaemonShadow.release.countDown()
    }
  }

  @Test
  @Config(instrumentedPackages = ["com.ciplnew.bugtracking.ndk"], shadows = [CrashDaemonShadow::class])
  fun `sends the merged envelope and writes the marker`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    val envelope = writeNativeEnvelope(timestamp = 1000)
    addExitInfo(service, pid = 1, timestamp = 2000, trace = tombstone())
    crashDaemon(envelope, CrashDaemon.SendResult.SENT)

    configureDaemon(service, pid = 1, fd = 10, tombstoneEnabled = true)
    awaitWorker()

    assertThat(CrashDaemonShadow.sends).containsExactly(listOf("${envelope.path}.merged", 2000L))
    assertThat(marker().readText()).isEqualTo("2000")
  }

  @Test
  @Config(instrumentedPackages = ["com.ciplnew.bugtracking.ndk"], shadows = [CrashDaemonShadow::class])
  fun `writes the marker when the merged envelope is kept`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    val envelope = writeNativeEnvelope(timestamp = 1000)
    addExitInfo(service, pid = 1, timestamp = 2000, trace = tombstone())
    crashDaemon(envelope, CrashDaemon.SendResult.KEPT)

    configureDaemon(service, pid = 1, fd = 10, tombstoneEnabled = true)
    awaitWorker()

    assertThat(marker().readText()).isEqualTo("2000")
  }

  @Test
  @Config(instrumentedPackages = ["com.ciplnew.bugtracking.ndk"], shadows = [CrashDaemonShadow::class])
  fun `keeps a newer marker`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    val envelope = writeNativeEnvelope(timestamp = 1000)
    addExitInfo(service, pid = 1, timestamp = 2000, trace = tombstone())
    crashDaemon(envelope, CrashDaemon.SendResult.SENT)
    marker().writeText("3000")

    configureDaemon(service, pid = 1, fd = 10, tombstoneEnabled = true)
    awaitWorker()

    assertThat(CrashDaemonShadow.sends).containsExactly(listOf("${envelope.path}.merged", 2000L))
    assertThat(marker().readText()).isEqualTo("3000")
  }

  @Test
  @Config(instrumentedPackages = ["com.ciplnew.bugtracking.ndk"], shadows = [CrashDaemonShadow::class])
  fun `writes the marker when the send fails`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    val envelope = writeNativeEnvelope(timestamp = 1000)
    addExitInfo(service, pid = 1, timestamp = 2000, trace = tombstone())
    crashDaemon(envelope, CrashDaemon.SendResult.FAILED)

    configureDaemon(service, pid = 1, fd = 10, tombstoneEnabled = true)
    awaitWorker()

    assertThat(CrashDaemonShadow.sends).containsExactly(listOf("${envelope.path}.merged", 2000L))
    assertThat(marker().readText()).isEqualTo("2000")
  }

  @Test
  @Config(instrumentedPackages = ["com.ciplnew.bugtracking.ndk"], shadows = [CrashDaemonShadow::class])
  fun `sends without a tombstone when the app did not crash natively`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    val envelope = writeNativeEnvelope(timestamp = 1000)
    addExitInfo(service, pid = 1, timestamp = 2000, reason = ApplicationExitInfo.REASON_SIGNALED)
    crashDaemon(envelope, CrashDaemon.SendResult.SENT)

    configureDaemon(service, pid = 1, fd = 10, tombstoneEnabled = true)
    awaitWorker()

    assertThat(CrashDaemonShadow.sends).containsExactly(listOf(envelope.path, 2000L))
    assertThat(marker().exists()).isFalse()
  }

  @Test
  @Config(instrumentedPackages = ["com.ciplnew.bugtracking.ndk"], shadows = [CrashDaemonShadow::class])
  fun `sends without a tombstone when it does not parse`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    val envelope = writeNativeEnvelope(timestamp = 1000)
    addExitInfo(service, pid = 1, timestamp = 2000, trace = "invalid".byteInputStream())
    crashDaemon(envelope, CrashDaemon.SendResult.SENT)

    configureDaemon(service, pid = 1, fd = 10, tombstoneEnabled = true)
    awaitWorker()

    assertThat(CrashDaemonShadow.sends).containsExactly(listOf(envelope.path, 2000L))
    assertThat(marker().readText()).isEqualTo("2000")
  }

  @Test
  @Config(instrumentedPackages = ["com.ciplnew.bugtracking.ndk"], shadows = [CrashDaemonShadow::class])
  fun `writes the marker when the tombstone stays unavailable`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    val envelope = writeNativeEnvelope(timestamp = 1000)
    addExitInfo(service, pid = 1, timestamp = 2000)
    crashDaemon(envelope, CrashDaemon.SendResult.SENT)

    val threads = Thread.getAllStackTraces().keys
    configureDaemon(service, pid = 1, fd = 10, tombstoneEnabled = true)
    val worker =
      (Thread.getAllStackTraces().keys - threads).single { it.name == "BugTrackNdkCrashService" }
    // pass the deadline once the worker polls for the tombstone
    while (worker.isAlive && worker.state != Thread.State.TIMED_WAITING) {
      Thread.yield()
    }
    ShadowSystemClock.advanceBy(30, TimeUnit.SECONDS)
    worker.join(5000)

    assertThat(CrashDaemonShadow.sends).containsExactly(listOf(envelope.path, 2000L))
    assertThat(marker().readText()).isEqualTo("2000")
  }

  @Test
  fun `closes the fds when it does not configure`() {
    val service = Robolectric.setupService(BugTrackNdkCrashService::class.java)
    val fds = listOf(descriptor(10), descriptor(11), descriptor(12), descriptor(13))

    val configured =
      service.configureDaemon(
        "db",
        null,
        fds[0],
        -1,
        0L,
        false,
        false,
        2000L,
        null,
        null,
        fds[1],
        fds[2],
        fds[3],
      )

    assertThat(configured).isFalse()
    fds.forEach { Mockito.verify(it).close() }
  }

  private fun addExitInfo(
    context: Context,
    pid: Int,
    timestamp: Long,
    reason: Int = ApplicationExitInfo.REASON_CRASH_NATIVE,
    trace: InputStream? = null,
  ) {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    shadowOf(activityManager)
      .addApplicationExitInfo(
        ApplicationExitInfoBuilder.newBuilder()
          .setPid(pid)
          .setReason(reason)
          .setTimestamp(timestamp)
          .setTraceInputStream(trace)
          .build(),
      )
  }

  private fun configureDaemon(
    service: BugTrackNdkCrashService,
    pid: Int,
    fd: Int,
    tombstoneEnabled: Boolean = false,
  ) {
    val configured =
      service.configureDaemon(
        "db",
        null,
        descriptor(fd + 3),
        pid,
        0L,
        tombstoneEnabled,
        false,
        2000L,
        null,
        null,
        descriptor(fd),
        descriptor(fd + 1),
        descriptor(fd + 2),
      )
    assertThat(configured).isTrue()
  }

  private fun writeNativeEnvelope(timestamp: Long): File {
    val event = BugTrackEvent(DateUtils.getDateTime(timestamp)).apply { platform = "native" }
    val file = File(app.cacheDir, ".bugtracking-native/test.run/${event.eventId}.envelope")
    file.parentFile!!.mkdirs()
    file.outputStream().use {
      options.serializer.serialize(BugTrackEnvelope.from(options.serializer, event, null), it)
    }
    return file
  }

  private fun tombstone(): InputStream =
    GZIPInputStream(File("../bugtracking-android-core/src/test/resources/tombstone.pb.gz").inputStream())

  private fun crashDaemon(envelope: File, result: CrashDaemon.SendResult) {
    CrashDaemonShadow.envelopePath = envelope.path
    CrashDaemonShadow.result = result
    CrashDaemonShadow.sends.clear()
  }

  private fun awaitWorker() {
    Thread.getAllStackTraces()
      .keys
      .filter { it.name == "BugTrackNdkCrashService" }
      .forEach { it.join(5000) }
  }

  private fun marker(): File = File(app.cacheDir, AndroidEnvelopeCache.LAST_TOMBSTONE_REPORT)

  private fun descriptor(fd: Int): ParcelFileDescriptor = mock { on { detachFd() } doReturn fd }

  // binds without connecting, as a service process that is still starting
  private inner class UnconnectedContext : ContextWrapper(app) {
    val connections = mutableListOf<ServiceConnection>()

    override fun bindService(
      service: Intent,
      flags: Int,
      executor: Executor,
      conn: ServiceConnection,
    ): Boolean {
      connections += conn
      return true
    }
  }

  private fun configure(configured: Boolean) =
    object : Binder() {
        var transactions = 0

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
          transactions++
          reply?.writeNoException()
          reply?.writeInt(if (configured) 1 else 0)
          return true
        }
      }
      .also { shadowOf(app).setComponentNameAndServiceForBindService(component, it) }
}

@Implements(com.ciplnew.bugtracking.ndk.BugTrackNdk::class)
class BlockingCrashDaemonShadow {
  companion object {
    val daemons = LinkedBlockingQueue<List<Any>>()
    val release = CountDownLatch(1)

    @Suppress("unused")
    @Implementation
    @JvmStatic
    fun runCrashDaemon(
      appPid: Int,
      appTid: Long,
      notifyFd: Int,
      readyFd: Int,
      messageFd: Int,
      shmFd: Int,
    ): CrashDaemon? {
      daemons.add(listOf(appPid, notifyFd, readyFd, messageFd, shmFd))
      release.await(10, TimeUnit.SECONDS)
      return null
    }
  }
}

@Implements(com.ciplnew.bugtracking.ndk.BugTrackNdk::class)
class CrashDaemonShadow {
  companion object {
    var envelopePath = ""
    var result = CrashDaemon.SendResult.SENT
    val sends = mutableListOf<List<Any>>()

    @Suppress("unused") @Implementation @JvmStatic fun loadNativeLibraries() {}

    @Suppress("unused", "UNUSED_PARAMETER")
    @Implementation
    @JvmStatic
    fun nativeRunCrashDaemon(
      appPid: Int,
      appTid: Long,
      notifyFd: Int,
      readyFd: Int,
      messageFd: Int,
      shmFd: Int,
    ): Long = 1L

    @Suppress("unused", "UNUSED_PARAMETER")
    @Implementation
    @JvmStatic
    fun nativeGetCrashEnvelopePath(handle: Long): String = envelopePath

    @Suppress("unused", "UNUSED_PARAMETER")
    @Implementation
    @JvmStatic
    fun nativeSendEnvelope(handle: Long, path: String, timeout: Long): Int {
      sends.add(listOf(path, timeout))
      return result.ordinal
    }
  }
}
