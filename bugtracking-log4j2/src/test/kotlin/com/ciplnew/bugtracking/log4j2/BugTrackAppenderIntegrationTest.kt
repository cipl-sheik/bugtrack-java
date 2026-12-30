package com.ciplnew.bugtracking.log4j2

import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.test.MockBugTrackServer
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasFlag
import com.ciplnew.bugtracking.test.logs
import kotlin.test.AfterTest
import kotlin.test.Test
import org.apache.logging.log4j.ThreadContext
import org.apache.logging.log4j.core.LoggerContext

class BugTrackAppenderIntegrationTest {
  private val server = MockBugTrackServer()

  // A context of its own, so the other tests' context keeps its configuration.
  private val loggerContext =
    LoggerContext(
      "bugtracking-appender-integration-test",
      null,
      javaClass.getResource("/bugtracking-appender-integration-test.xml")!!.toURI(),
    )

  @AfterTest
  fun teardown() {
    loggerContext.stop()
    BugTrack.close()
    server.close()
    ThreadContext.clearAll()
    System.clearProperty("integrationTestDsn")
    System.clearProperty("bugtracking.logs.enabled")
  }

  @Test
  fun `appender configured from XML sends events, breadcrumbs and logs`() {
    System.setProperty("integrationTestDsn", server.dsn)
    // The appender has no attribute for logs, so they're enabled the way an app's bugtracking.properties
    // would: as external configuration.
    System.setProperty("bugtracking.logs.enabled", "true")
    loggerContext.start()
    val logger = loggerContext.getLogger(BugTrackAppenderIntegrationTest::class.java.name)

    logger.debug("Hello BugTrack!")
    ThreadContext.put("userId", "user-1")
    BugTrack.setAttribute("user.type", "admin")
    BugTrack.setAttribute("feature.version", 2)
    BugTrack.setAttribute("debug.enabled", true)
    BugTrack.addFeatureFlag("my-feature-flag", true)
    logger.info("User has made a purchase of product: {}", 445)
    logger.warn("Important warning")
    logger.error("Something went wrong", RuntimeException("Invalid productId=445"))
    BugTrack.flush(5000)

    val warning = server.awaitEnvelope { it.event()?.level == BugTrackLevel.WARNING }.event()!!
    assertThat(warning.message!!.message).isEqualTo("Important warning")
    assertThat(warning.tags).containsEntry("userId", "user-1")
    assertThat(warning.hasFlag("my-feature-flag", true)).isTrue()

    val error = server.awaitEnvelope { it.event()?.level == BugTrackLevel.ERROR }.event()!!
    assertThat(error.message!!.formatted).isEqualTo("Something went wrong")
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
