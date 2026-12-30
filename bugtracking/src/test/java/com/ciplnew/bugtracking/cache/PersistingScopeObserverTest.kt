package com.ciplnew.bugtracking.cache

import com.ciplnew.bugtracking.Breadcrumb
import com.ciplnew.bugtracking.DateUtils
import com.ciplnew.bugtracking.Scope
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.SpanContext
import com.ciplnew.bugtracking.SpanId
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.BREADCRUMBS_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.CONTEXTS_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.ENVIRONMENT_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.EXTRAS_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.FINGERPRINT_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.LEVEL_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.REPLAY_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.REQUEST_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.TAGS_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.TRACE_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.TRANSACTION_FILENAME
import com.ciplnew.bugtracking.cache.PersistingScopeObserver.USER_FILENAME
import com.ciplnew.bugtracking.protocol.App
import com.ciplnew.bugtracking.protocol.Browser
import com.ciplnew.bugtracking.protocol.Contexts
import com.ciplnew.bugtracking.protocol.Device
import com.ciplnew.bugtracking.protocol.Device.DeviceOrientation.PORTRAIT
import com.ciplnew.bugtracking.protocol.Gpu
import com.ciplnew.bugtracking.protocol.OperatingSystem
import com.ciplnew.bugtracking.protocol.Request
import com.ciplnew.bugtracking.protocol.BugTrackId
import com.ciplnew.bugtracking.protocol.User
import com.ciplnew.bugtracking.test.ImmediateExecutorService
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

class StoreScopeValue<T>(private val store: PersistingScopeObserver.(T, Scope) -> Unit) {
  operator fun invoke(value: T, observer: PersistingScopeObserver, scope: Scope) {
    observer.store(value, scope)
  }
}

class DeleteScopeValue(private val delete: PersistingScopeObserver.(Scope) -> Unit) {
  operator fun invoke(observer: PersistingScopeObserver, scope: Scope) {
    observer.delete(scope)
  }
}

class DeletedEntityProvider<T>(private val provider: (Scope) -> T?) {
  operator fun invoke(scope: Scope): T? = provider(scope)
}

@RunWith(Parameterized::class)
class PersistingScopeObserverTest<T>(
  private val entity: T,
  private val store: StoreScopeValue<T>,
  private val filename: String,
  private val delete: DeleteScopeValue,
  private val deletedEntity: DeletedEntityProvider<T>,
) {
  @get:Rule val tmpDir = TemporaryFolder()

  class Fixture {
    val options = BugTrackOptions()
    val scope = Scope(options)

    fun getSut(cacheDir: TemporaryFolder): PersistingScopeObserver {
      options.run {
        executorService = ImmediateExecutorService()
        cacheDirPath = cacheDir.newFolder().absolutePath
      }
      return PersistingScopeObserver(options)
    }
  }

  private val fixture = Fixture()

  @Test
  fun `store and delete scope value`() {
    val sut = fixture.getSut(tmpDir)
    store(entity, sut, fixture.scope)

    val persisted = sut.read()
    assertEquals(entity, persisted)

    delete(sut, fixture.scope)
    val persistedAfterDeletion = sut.read()
    assertEquals(deletedEntity(fixture.scope), persistedAfterDeletion)
  }

  private fun PersistingScopeObserver.read(): Any? =
    read(
      fixture.options,
      filename,
      // need to cast breadcrumbs to a regular List, not kotlin lists
      if (entity!!::class.java.name.contains("List")) List::class.java else entity!!::class.java,
    )

  companion object {
    private fun user(): Array<Any?> =
      arrayOf(
        User().apply {
          email = "user@user.com"
          id = "c4d61c1b-c144-431e-868f-37a46be5e5f2"
          ipAddress = "192.168.0.1"
        },
        StoreScopeValue<User> { user, _ -> setUser(user) },
        USER_FILENAME,
        DeleteScopeValue { setUser(null) },
        DeletedEntityProvider { null },
      )

    private fun breadcrumbs(): Array<Any?> =
      arrayOf(
        listOf(
          Breadcrumb.navigation("one", "two"),
          Breadcrumb.userInteraction("click", "viewId", "viewClass"),
        ),
        StoreScopeValue<List<Breadcrumb>> { breadcrumbs, _ ->
          breadcrumbs.forEach { addBreadcrumb(it) }
        },
        BREADCRUMBS_FILENAME,
        DeleteScopeValue { setBreadcrumbs(emptyList()) },
        DeletedEntityProvider { emptyList<Breadcrumb>() },
      )

    private fun legacyBreadcrumbs(): Array<Any?> =
      arrayOf(
        emptyList<Breadcrumb>(),
        StoreScopeValue<List<Breadcrumb>> { _, scope ->
          PersistingScopeObserver.store(
            scope.options,
            listOf(
              Breadcrumb.navigation("one", "two"),
              Breadcrumb.userInteraction("click", "viewId", "viewClass"),
            ),
            BREADCRUMBS_FILENAME,
          )
        },
        BREADCRUMBS_FILENAME,
        DeleteScopeValue { setBreadcrumbs(emptyList()) },
        DeletedEntityProvider { emptyList<Breadcrumb>() },
      )

    private fun tags(): Array<Any?> =
      arrayOf(
        mapOf("one" to "two", "tag" to "none"),
        StoreScopeValue<Map<String, String>> { tags, _ -> setTags(tags) },
        TAGS_FILENAME,
        DeleteScopeValue { setTags(emptyMap()) },
        DeletedEntityProvider { emptyMap<String, String>() },
      )

    private fun extras(): Array<Any?> =
      arrayOf(
        mapOf("one" to listOf("thing1", "thing2"), "two" to 2, "three" to 3.2),
        StoreScopeValue<Map<String, Any>> { extras, _ -> setExtras(extras) },
        EXTRAS_FILENAME,
        DeleteScopeValue { setExtras(emptyMap()) },
        DeletedEntityProvider { emptyMap<String, Any>() },
      )

    private fun request(): Array<Any?> =
      arrayOf(
        Request().apply {
          url = "https://google.com"
          method = "GET"
          queryString = "search"
          cookies = "d84f4cfc-5310-4818-ad4f-3f8d22ceaca8"
          fragment = "fragment"
          bodySize = 1000
        },
        StoreScopeValue<Request> { request, _ -> setRequest(request) },
        REQUEST_FILENAME,
        DeleteScopeValue { setRequest(null) },
        DeletedEntityProvider { null },
      )

    private fun fingerprint(): Array<Any?> =
      arrayOf(
        listOf("finger", "print"),
        StoreScopeValue<List<String>> { fingerprint, _ -> setFingerprint(fingerprint) },
        FINGERPRINT_FILENAME,
        DeleteScopeValue { setFingerprint(emptyList()) },
        DeletedEntityProvider { emptyList<String>() },
      )

    private fun level(): Array<Any?> =
      arrayOf(
        BugTrackLevel.WARNING,
        StoreScopeValue<BugTrackLevel> { level, _ -> setLevel(level) },
        LEVEL_FILENAME,
        DeleteScopeValue { setLevel(null) },
        DeletedEntityProvider { null },
      )

    private fun environment(): Array<Any?> =
      arrayOf(
        "staging",
        StoreScopeValue<String> { environment, _ -> setEnvironment(environment) },
        ENVIRONMENT_FILENAME,
        DeleteScopeValue { setEnvironment(null) },
        DeletedEntityProvider { null },
      )

    private fun transaction(): Array<Any?> =
      arrayOf(
        "MainActivity",
        StoreScopeValue<String> { transaction, _ -> setTransaction(transaction) },
        TRANSACTION_FILENAME,
        DeleteScopeValue { setTransaction(null) },
        DeletedEntityProvider { null },
      )

    private fun trace(): Array<Any?> =
      arrayOf(
        SpanContext(BugTrackId(), SpanId(), "ui.load", null, null),
        StoreScopeValue<SpanContext> { trace, scope -> setTrace(trace, scope) },
        TRACE_FILENAME,
        DeleteScopeValue { scope -> setTrace(null, scope) },
        DeletedEntityProvider { scope -> scope.propagationContext.toSpanContext() },
      )

    private fun contexts(): Array<Any?> =
      arrayOf(
        Contexts().apply {
          setApp(
            App().apply {
              appBuild = "1"
              appIdentifier = "com.ciplnew.bugtracking.sample"
              appName = "sample"
              appStartTime = DateUtils.getCurrentDateTime()
              buildType = "debug"
              appVersion = "2021"
            },
          )
          setBrowser(Browser().apply { name = "Chrome" })
          setDevice(
            Device().apply {
              name = "Pixel 3XL"
              manufacturer = "Google"
              brand = "Pixel"
              family = "Pixels"
              model = "3XL"
              isCharging = true
              isOnline = true
              orientation = PORTRAIT
              isSimulator = false
              memorySize = 4096
              freeMemory = 2048
              usableMemory = 1536
              isLowMemory = false
              storageSize = 64000
              freeStorage = 32000
              screenWidthPixels = 1080
              screenHeightPixels = 1920
              screenDpi = 446
              connectionType = "wifi"
              batteryTemperature = 37.0f
              batteryLevel = 92.0f
              locale = "en-US"
            },
          )
          setGpu(
            Gpu().apply {
              vendorName = "GeForce"
              memorySize = 1000
            },
          )
          setOperatingSystem(
            OperatingSystem().apply {
              isRooted = true
              build = "2021.123_alpha"
              name = "Android"
              version = "12"
            },
          )
        },
        StoreScopeValue<Contexts> { contexts, _ -> setContexts(contexts) },
        CONTEXTS_FILENAME,
        DeleteScopeValue { setContexts(Contexts()) },
        DeletedEntityProvider { Contexts() },
      )

    private fun replayId(): Array<Any?> =
      arrayOf(
        "64cf554cc8d74c6eafa3e08b7c984f6d",
        StoreScopeValue<String> { replayId, _ -> setReplayId(BugTrackId(replayId)) },
        REPLAY_FILENAME,
        DeleteScopeValue { setReplayId(BugTrackId.EMPTY_ID) },
        DeletedEntityProvider { BugTrackId.EMPTY_ID.toString() },
      )

    @JvmStatic
    @Parameterized.Parameters(name = "{2}")
    fun data(): Collection<Array<Any?>> =
      listOf(
        user(),
        breadcrumbs(),
        legacyBreadcrumbs(),
        tags(),
        extras(),
        request(),
        fingerprint(),
        level(),
        environment(),
        transaction(),
        trace(),
        contexts(),
        replayId(),
      )
  }
}
