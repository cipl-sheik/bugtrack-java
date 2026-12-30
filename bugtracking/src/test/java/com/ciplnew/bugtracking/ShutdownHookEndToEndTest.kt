package com.ciplnew.bugtracking

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.test.ChildJvmApp
import com.ciplnew.bugtracking.test.MockBugTrackServer
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasLogWithBody
import com.ciplnew.bugtracking.test.hasMetric
import com.ciplnew.bugtracking.test.logs
import com.ciplnew.bugtracking.test.metrics
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * Runs an app in its own JVM that returns from `main` without flushing or closing BugTrack, as most
 * apps do, so only the shutdown hook can deliver what it reported.
 */
class ShutdownHookEndToEndTest {
  private val server = MockBugTrackServer()

  @AfterTest
  fun teardown() {
    server.close()
  }

  @Test
  fun `the shutdown hook delivers what an app reported before it exited`() {
    ChildJvmApp.start(
        mainClass = ExitWithoutFlushApp::class.java.name,
        classpath = System.getProperty("java.class.path"),
        args = listOf(server.dsn),
      )
      .use { app ->
        // A timeout here means a thread the SDK started kept the JVM from exiting.
        assertThat(app.awaitExit()).isEqualTo(0)
      }

    server.awaitEnvelope { it.event()?.message?.formatted == "Reported before exit" }
    server.awaitEnvelope { it.logs()?.hasLogWithBody("Logged before exit") == true }
    server.awaitEnvelope { it.metrics()?.hasMetric("exitMetric", "counter", 1.0) == true }
  }
}

/** Reports an event, a log and a metric, then returns without flushing or closing BugTrack. */
object ExitWithoutFlushApp {
  @JvmStatic
  fun main(args: Array<String>) {
    BugTrack.init {
      it.dsn = args[0]
      it.logs.isEnabled = true
    }
    BugTrack.captureMessage("Reported before exit")
    BugTrack.logger().info("Logged before exit")
    BugTrack.metrics().count("exitMetric")
  }
}
