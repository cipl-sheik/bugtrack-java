package com.ciplnew.bugtracking.logback

import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.joran.JoranConfigurator
import com.google.common.truth.Truth.assertThat
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.test.MockBugTrackServer
import com.ciplnew.bugtracking.test.event
import com.ciplnew.bugtracking.test.hasFlag
import com.ciplnew.bugtracking.test.logs
import kotlin.test.AfterTest
import kotlin.test.Test
import org.slf4j.MDC

class BugTrackAppenderIntegrationTest {
  private val server = MockBugTrackServer()
  private val loggerContext = LoggerContext()

  @AfterTest
  fun teardown() {
    loggerContext.stop()
    BugTrack.close()
    server.close()
    MDC.clear()
  }

  @Test
  fun `appender configured from XML sends events, breadcrumbs and logs`() {
    loggerContext.putProperty("dsn", server.dsn)
    JoranConfigurator()
      .apply { context = loggerContext }
      .doConfigure(javaClass.getResource("/bugtracking-appender-integration-test.xml"))
    val logger = loggerContext.getLogger(BugTrackAppenderIntegrationTest::class.java)

    logger.debug("Hello BugTrack!")
    MDC.put("userId", "user-1")
    BugTrack.setAttribute("user.type", "admin")
    BugTrack.setAttribute("feature.version", 2)
    BugTrack.setAttribute("debug.enabled", true)
    BugTrack.addFeatureFlag("my-feature-flag", true)
    logger.warn("important warning")
    logger.info("User has made a purchase of product: {}", 445)
    logger.error("Something went wrong", RuntimeException("Invalid productId=445"))
    BugTrack.flush(5000)

    val warning = server.awaitEnvelope { it.event()?.level == BugTrackLevel.WARNING }.event()!!
    assertThat(warning.message!!.message).isEqualTo("important warning")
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
