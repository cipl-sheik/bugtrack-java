package com.ciplnew.bugtracking.spring.boot.jakarta

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.LoggerContext
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.Appender
import com.ciplnew.bugtracking.ITransportFactory
import com.ciplnew.bugtracking.NoOpTransportFactory
import com.ciplnew.bugtracking.logback.BugTrackAppender
import kotlin.test.BeforeTest
import kotlin.test.Test
import org.assertj.core.api.Assertions.assertThat
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.FilteredClassLoader
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

class BugTrackLogbackAppenderAutoConfigurationTest {

  // Base context runner with performance optimizations
  private val baseContextRunner =
    ApplicationContextRunner()
      .withConfiguration(
        AutoConfigurations.of(
          BugTrackLogbackAppenderAutoConfiguration::class.java,
          BugTrackAutoConfiguration::class.java,
        ),
      )
      .withPropertyValues(
        // Speed up tests by reducing timeouts and disabling expensive operations
        "bugtracking.shutdownTimeoutMillis=0",
        "bugtracking.sessionFlushTimeoutMillis=0",
        "bugtracking.flushTimeoutMillis=0",
        "bugtracking.readTimeoutMillis=50",
        "bugtracking.connectionTimeoutMillis=50",
        "bugtracking.send-modules=false", // Disable expensive module sending
        "bugtracking.attach-stacktrace=false", // Disable expensive stacktrace collection
        "bugtracking.attach-threads=false", // Disable expensive thread info
        "bugtracking.enable-backpressure-handling=false",
        "bugtracking.enable-spotlight=false",
        "bugtracking.debug=false",
        "bugtracking.max-breadcrumbs=0", // Disable breadcrumb collection for performance
      )

  // Use the optimized base runner by default
  private val contextRunner =
    baseContextRunner.withUserConfiguration(
      NoOpTransportConfiguration::class.java,
    ) // Use no-op transport to avoid network calls

  // Specialized context runner for tests requiring DSN
  private val dsnEnabledRunner =
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(
        NoOpTransportConfiguration::class.java,
      ) // Use no-op transport to avoid network calls

  private val rootLogger = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger

  @BeforeTest
  fun `reset Logback context`() {
    val loggerContext = LoggerFactory.getILoggerFactory() as LoggerContext
    loggerContext.reset()
  }

  @Test
  fun `does not configure BugTrackAppender when auto-configuration dsn is not set`() {
    contextRunner.run { assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).isEmpty() }
  }

  @Test
  fun `configures BugTrackAppender`() {
    dsnEnabledRunner.run {
      assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).hasSize(1)
    }
  }

  @Test
  fun `configures BugTrackAppender for configured loggers`() {
    dsnEnabledRunner
      .withPropertyValues("bugtracking.logging.loggers[0]=foo.bar", "bugtracking.logging.loggers[1]=baz")
      .run {
        val fooBarLogger = LoggerFactory.getLogger("foo.bar") as Logger
        val bazLogger = LoggerFactory.getLogger("baz") as Logger

        assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).hasSize(0)
        assertThat(fooBarLogger.getAppenders(BugTrackAppender::class.java)).hasSize(1)
        assertThat(bazLogger.getAppenders(BugTrackAppender::class.java)).hasSize(1)
      }
  }

  @Test
  fun `configures BugTrackAppender for none of the loggers if so configured`() {
    dsnEnabledRunner.withPropertyValues("bugtracking.logging.loggers=").run {
      val fooBarLogger = LoggerFactory.getLogger("foo.bar") as Logger
      val bazLogger = LoggerFactory.getLogger("baz") as Logger

      assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).hasSize(0)
      assertThat(fooBarLogger.getAppenders(BugTrackAppender::class.java)).hasSize(0)
      assertThat(bazLogger.getAppenders(BugTrackAppender::class.java)).hasSize(0)
    }
  }

  @Test
  fun `sets BugTrackAppender properties`() {
    dsnEnabledRunner
      .withPropertyValues(
        "bugtracking.logging.minimum-event-level=info",
        "bugtracking.logging.minimum-breadcrumb-level=debug",
        "bugtracking.logging.minimum-level=error",
      )
      .run {
        val appenders = rootLogger.getAppenders(BugTrackAppender::class.java)
        assertThat(appenders).hasSize(1)
        val bugtrackingAppender = appenders[0] as BugTrackAppender

        assertThat(bugtrackingAppender.minimumBreadcrumbLevel).isEqualTo(Level.DEBUG)
        assertThat(bugtrackingAppender.minimumEventLevel).isEqualTo(Level.INFO)
        assertThat(bugtrackingAppender.minimumLevel).isEqualTo(Level.ERROR)
      }
  }

  @Test
  fun `does not configure BugTrackAppender when logging is disabled`() {
    contextRunner.withPropertyValues("bugtracking.logging.enabled=false").run {
      assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).isEmpty()
    }
  }

  @Test
  fun `does not configure BugTrackAppender when appender is already configured`() {
    val loggerContext = LoggerFactory.getILoggerFactory() as LoggerContext
    val bugtrackingAppender = BugTrackAppender()
    bugtrackingAppender.name = "customAppender"
    bugtrackingAppender.context = loggerContext
    bugtrackingAppender.start()
    rootLogger.addAppender(bugtrackingAppender)

    dsnEnabledRunner.run {
      val appenders = rootLogger.getAppenders(BugTrackAppender::class.java)
      assertThat(appenders).hasSize(1)
      assertThat(appenders.first().name).isEqualTo("customAppender")
    }
  }

  @Test
  fun `does not configure BugTrackAppender when logback is not on the classpath`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(LoggerContext::class.java))
      .run { assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).isEmpty() }
  }

  @Test
  fun `does not configure BugTrackAppender when bugtracking-logback module is not on the classpath`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(BugTrackAppender::class.java))
      .run { assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).isEmpty() }
  }

  @Configuration(proxyBeanMethods = false)
  open class NoOpTransportConfiguration {

    @Bean
    open fun noOpTransportFactory(): ITransportFactory {
      return NoOpTransportFactory.getInstance()
    }
  }
}

fun <T> Logger.getAppenders(clazz: Class<T>): List<Appender<ILoggingEvent>> {
  return this.iteratorForAppenders().asSequence().toList().filter { it.javaClass == clazz }
}
