package com.ciplnew.bugtracking.android.timber

import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ITransportFactory
import com.ciplnew.bugtracking.ScopesAdapter
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackLogLevel
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.protocol.SdkVersion
import com.ciplnew.bugtracking.transport.ITransport
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import timber.log.Timber

class BugTrackTimberIntegrationTest {
  private class Fixture {
    val scopes = mock<IScopes>()
    val options = BugTrackOptions().apply { sdkVersion = SdkVersion("test", "1.2.3") }

    init {
      whenever(scopes.options).thenReturn(options)
    }

    fun getSut(
      minEventLevel: BugTrackLevel = BugTrackLevel.ERROR,
      minBreadcrumbLevel: BugTrackLevel = BugTrackLevel.INFO,
      minLogsLevel: BugTrackLogLevel = BugTrackLogLevel.INFO,
    ): BugTrackTimberIntegration =
      BugTrackTimberIntegration(
        minEventLevel = minEventLevel,
        minBreadcrumbLevel = minBreadcrumbLevel,
        minLogsLevel = minLogsLevel,
      )
  }

  private val fixture = Fixture()

  @BeforeTest
  fun beforeTest() {
    Timber.uprootAll()
  }

  @Test
  fun `Integrations plants a tree into Timber on register`() {
    val sut = fixture.getSut()
    sut.register(fixture.scopes, fixture.options)

    assertEquals(1, Timber.treeCount())

    val trees = Timber.forest()
    val first = trees.first()
    assertTrue(first is BugTrackTimberTree)
  }

  @Test
  fun `Integrations plants the BugTrackTimberTree tree`() {
    val sut = fixture.getSut()
    sut.register(fixture.scopes, fixture.options)

    Timber.e(Throwable())
    verify(fixture.scopes).captureEvent(any())
  }

  @Test
  fun `Integrations removes a tree from Timber on close integration`() {
    val sut = fixture.getSut()
    sut.register(fixture.scopes, fixture.options)

    assertEquals(1, Timber.treeCount())

    sut.close()
    assertEquals(0, Timber.treeCount())
  }

  @Test
  fun `Integrations do not throw if close is called before register`() {
    val sut = fixture.getSut()
    sut.close()

    assertEquals(0, Timber.treeCount())
  }

  @Test
  fun `Integrations pass the right min levels`() {
    val sut =
      fixture.getSut(
        minEventLevel = BugTrackLevel.INFO,
        minBreadcrumbLevel = BugTrackLevel.DEBUG,
        minLogsLevel = BugTrackLogLevel.TRACE,
      )
    sut.register(fixture.scopes, fixture.options)

    assertEquals(sut.minEventLevel, BugTrackLevel.INFO)
    assertEquals(sut.minBreadcrumbLevel, BugTrackLevel.DEBUG)
    assertEquals(sut.minLogsLevel, BugTrackLogLevel.TRACE)
  }

  @Test
  fun `Integration adds itself to the package list`() {
    val sut = fixture.getSut()
    sut.register(fixture.scopes, fixture.options)

    assertTrue(
      fixture.options.sdkVersion!!.packageSet.any {
        it.name == "maven:io.github.cipl-sheik:bugtracking-android-timber" && it.version == BuildConfig.VERSION_NAME
      },
    )
  }

  @Test
  fun `Integration adds itself to the integration list`() {
    val sut = fixture.getSut()
    sut.register(fixture.scopes, fixture.options)

    assertTrue(fixture.options.sdkVersion!!.integrationSet.contains("Timber"))
  }

  @Test
  fun `a beforeSend callback that logs via Timber does not recurse`() {
    // End-to-end guard against SDK-CRASHES-JAVA-3T3H style recursion: with a real BugTrack instance,
    // a beforeSend callback that logs through the planted BugTrackTimberTree must not loop back into
    // capture forever.
    val transport = mock<ITransport>()
    val transportFactory = mock<ITransportFactory>()
    whenever(transportFactory.create(any(), any())).thenReturn(transport)

    var beforeSendInvocations = 0
    BugTrack.init { options ->
      options.dsn = "https://key@bugtracking.io/123"
      options.setTransportFactory(transportFactory)
      options.beforeSend = BugTrackOptions.BeforeSendCallback { event, _ ->
        beforeSendInvocations++
        Timber.e("logging from beforeSend")
        event
      }
    }
    Timber.plant(
      BugTrackTimberTree(
        ScopesAdapter.getInstance(),
        BugTrackLevel.ERROR,
        BugTrackLevel.INFO,
        BugTrackLogLevel.INFO,
      ),
    )

    try {
      Timber.e("outer error")

      // Without the core re-entrancy guard this recurses until a StackOverflowError. The nested
      // Timber.e is dropped before its own beforeSend, so the callback runs exactly once.
      assertEquals(1, beforeSendInvocations)
    } finally {
      BugTrack.close()
    }
  }
}
