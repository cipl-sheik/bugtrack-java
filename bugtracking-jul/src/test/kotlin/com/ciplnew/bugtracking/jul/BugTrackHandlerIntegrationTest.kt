package com.ciplnew.bugtracking.jul

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.test.MockBugTrackServer
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasFlag
import com.ciplnew.bugtracking.test.logs
import java.util.logging.Level
import java.util.logging.LogManager
import java.util.logging.Logger
import kotlin.test.AfterTest
import kotlin.test.Test

class BugTrackHandlerIntegrationTest {
  private val server = MockBugTrackServer()

  @AfterTest
  fun teardown() {
    // Back to the configuration the other tests read, which also closes this test's handler.
    LogManager.getLogManager().readConfiguration()
    BugTrack.close()
    server.close()
    System.clearProperty("bugtracking.dsn")
  }

  @Test
  fun `handler configured from logging properties sends events, breadcrumbs and logs`() {
    // The handler reads the DSN as external configuration, as an app's bugtracking.properties would
    // set it. The module's test bugtracking.properties enables logs.
    System.setProperty("bugtracking.dsn", server.dsn)
    javaClass.getResourceAsStream("/bugtracking-handler-integration-test.properties")!!.use {
      LogManager.getLogManager().readConfiguration(it)
    }
    // Outside com.ciplnew.bugtracking, whose loggers the handler drops so it doesn't capture the SDK's own logs.
    val logger = Logger.getLogger("com.example.App")

    logger.config("Hello BugTrack!")
    BugTrack.setAttribute("user.type", "admin")
    BugTrack.setAttribute("feature.version", 2)
    BugTrack.setAttribute("debug.enabled", true)
    BugTrack.addFeatureFlag("my-feature-flag", true)
    logger.warning("important warning")
    logger.log(Level.INFO, "User has made a purchase of product: %d", 445)
    logger.log(Level.SEVERE, "Something went wrong", RuntimeException("Invalid productId=445"))
    BugTrack.flush(5000)

    val warning = server.awaitEnvelope { it.event()?.level == BugTrackLevel.WARNING }.event()!!
    assertThat(warning.message!!.message).isEqualTo("important warning")
    assertThat(warning.hasFlag("my-feature-flag", true)).isTrue()

    val error = server.awaitEnvelope { it.event()?.level == BugTrackLevel.ERROR }.event()!!
    assertThat(error.message!!.message).isEqualTo("Something went wrong")
    assertThat(error.exceptions!!.map { it.type to it.value })
      .contains("RuntimeException" to "Invalid productId=445")
    assertThat(error.breadcrumbs!!.map { it.message to it.level })
      .containsAtLeast(
        "Hello BugTrack!" to BugTrackLevel.DEBUG,
        "User has made a purchase of product: 445" to BugTrackLevel.INFO,
      )

    val logs = server.awaitEnvelope { it.logs() != null }.logs()!!
    assertThat(logs.items.map { it.body }).contains("User has made a purchase of product: 445")
    val failureLog = logs.items.single { it.body == "Something went wrong" }
    assertThat(failureLog.attributes!!.mapValues { it.value.value })
      .containsAtLeast("user.type", "admin", "feature.version", 2, "debug.enabled", true)
  }
}
