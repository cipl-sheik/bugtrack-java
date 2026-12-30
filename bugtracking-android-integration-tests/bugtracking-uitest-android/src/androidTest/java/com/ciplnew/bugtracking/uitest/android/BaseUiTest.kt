package com.ciplnew.bugtracking.uitest.android

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso
import androidx.test.espresso.IdlingPolicies
import androidx.test.espresso.IdlingRegistry
import androidx.test.espresso.idling.CountingIdlingResource
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.AndroidJUnitRunner
import com.ciplnew.bugtracking.JsonSerializer
import com.ciplnew.bugtracking.ProfilingTraceData
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrack.OptionsConfiguration
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackItemType
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.android.core.BugTrackAndroid
import com.ciplnew.bugtracking.android.core.BugTrackAndroidOptions
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import com.ciplnew.bugtracking.test.applyTestOptions
import com.ciplnew.bugtracking.test.initForTest
import com.ciplnew.bugtracking.uitest.android.mockservers.MockRelay
import java.io.FileInputStream
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

abstract class BaseUiTest {
  /** Runner of the test. */
  protected lateinit var runner: AndroidJUnitRunner

  /** Application context for the current test. */
  protected lateinit var context: Context

  /** Mock dsn used to send envelopes to our mock [relay] server. */
  protected lateinit var mockDsn: String
    // The mockDsn cannot be changed. If a custom dsn needs to be used, it can be set in the options
    // as usual
    private set

  /**
   * Idling resource that will be checked by the relay server (if [initBugTrack] param
   * relayWaitForRequests is true). This should be increased to match any envelope that will be sent
   * during the test, so that they can later be checked.
   */
  protected val relayIdlingResource = CountingIdlingResource("relay-requests")

  /** Mock relay server that receives all envelopes sent during the test. */
  protected val relay = MockRelay(false, relayIdlingResource)

  protected fun runCommand(cmd: String) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val pfd = automation.executeShellCommand(cmd)
    try {
      FileInputStream(pfd.fileDescriptor).readBytes()
    } catch (e: Throwable) {
      // ignored
    }
    pfd.close()
  }

  private fun disableDontKeepActivities() {
    runCommand("settings put global always_finish_activities 0")
  }

  fun disableSystemAnimations() {
    runCommand("settings put global window_animation_scale 0")
    runCommand("settings put global transition_animation_scale 0")
    runCommand("settings put global animator_duration_scale 0")
  }

  @BeforeTest
  fun baseSetUp() {
    runner = InstrumentationRegistry.getInstrumentation() as AndroidJUnitRunner
    IdlingPolicies.setIdlingResourceTimeout(10, TimeUnit.SECONDS)
    context = ApplicationProvider.getApplicationContext()
    context.cacheDir.deleteRecursively()
    relay.start()
    mockDsn = relay.createMockDsn()
    disableDontKeepActivities()
    disableSystemAnimations()
  }

  @AfterTest
  fun baseFinish() {
    IdlingRegistry.getInstance().unregister(relayIdlingResource)
    relay.shutdown()
    BugTrack.close()
  }

  /**
   * Initializes the BugTrack sdk through [BugTrackAndroid.init] with a default dsn used to catch
   * envelopes with [relay]. [relayWaitForRequests] sets whether [relay] should wait for all the
   * envelopes sent when doing assertions. If true, [relayIdlingResource] should be increased to
   * match any envelope that will be sent during the test. BugTrack options can be adjusted as usual
   * through [optionsConfiguration].
   */
  protected fun initBugTrack(
    relayWaitForRequests: Boolean = false,
    context: Context = this.context,
    optionsConfiguration: ((options: BugTrackAndroidOptions) -> Unit)? = null,
  ) {
    relay.waitForRequests = relayWaitForRequests
    if (relayWaitForRequests) {
      IdlingRegistry.getInstance().register(relayIdlingResource)
    }
    initForTest(context) {
      it.dsn = mockDsn
      it.isDebug = true
      // We don't use test orchestrator, due to problems with Saucelabs.
      // So the app data is not deleted between tests. Thus, We don't know when sessions will
      // actually be sent.
      // To avoid any interference between tests we can just disable them by default.
      it.isEnableAutoSessionTracking = false
      optionsConfiguration?.invoke(it)
    }
  }
}

/** Waits until the BugTrack SDK is idle. */
fun waitUntilIdle() {
  // We rely on Espresso's idling resources.
  Espresso.onIdle()
}

/** Whether bugtracking-android-replay is on the classpath (APPLY_BUGTRACK_INTEGRATIONS=true). */
fun isReplayAvailable(): Boolean = classExists("com.ciplnew.bugtracking.android.replay.ReplayIntegration")

fun classExists(className: String): Boolean {
  try {
    Class.forName(className)
    return true
  } catch (exception: ClassNotFoundException) {
    // no-op
  }
  return false
}

fun initForTest(
  context: Context,
  optionsConfiguration: OptionsConfiguration<BugTrackAndroidOptions>,
) {
  BugTrackAndroid.init(context) {
    applyTestOptions(it)
    optionsConfiguration.configure(it)
  }
}

/**
 * Function used to describe the content of the envelope to print in the logs. For debugging
 * purposes only.
 */
internal fun BugTrackEnvelope.describeForTest(): String {
  var descr = ""
  items.forEach { item ->
    when (item.header.type) {
      BugTrackItemType.Event -> {
        val deserialized =
          JsonSerializer(BugTrackOptions())
            .deserialize(item.data.inputStream().reader(), BugTrackEvent::class.java)!!
        descr += "Event (${deserialized.eventId}) - message: ${deserialized.message?.formatted} -- "
      }
      BugTrackItemType.Transaction -> {
        val deserialized =
          JsonSerializer(BugTrackOptions())
            .deserialize(item.data.inputStream().reader(), BugTrackTransaction::class.java)!!
        descr +=
          "Transaction (${deserialized.eventId}) - transaction: ${deserialized.transaction} - spans: ${deserialized.spans.joinToString { "${it.op} ${it.description}" }} -- "
      }
      BugTrackItemType.Profile -> {
        val deserialized =
          JsonSerializer(BugTrackOptions())
            .deserialize(item.data.inputStream().reader(), ProfilingTraceData::class.java)!!
        descr +=
          "Profile (${deserialized.profileId}) - transactionName: ${deserialized.transactionName} -- "
      }
      else -> {
        descr += "${item.header.type} -- "
      }
    }
  }
  return "*** Envelope: $descr ***"
}
