package com.ciplnew.bugtracking.spring.boot.jakarta

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.ciplnew.bugtracking.ITransportFactory
import com.ciplnew.bugtracking.NoOpTransportFactory
import com.ciplnew.bugtracking.ScopesAdapter
import com.ciplnew.bugtracking.log4j2.BugTrackAppender
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import org.apache.logging.log4j.Level
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.core.Appender
import org.apache.logging.log4j.core.LoggerContext
import org.apache.logging.log4j.core.config.DefaultConfiguration
import org.apache.logging.log4j.core.config.LoggerConfig
import org.assertj.core.api.Assertions.assertThat
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.FilteredClassLoader
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

class BugTrackLog4j2AppenderAutoConfigurationTest {

  private val baseContextRunner =
    ApplicationContextRunner()
      .withConfiguration(
        AutoConfigurations.of(
          BugTrackLog4j2AppenderAutoConfiguration::class.java,
          BugTrackAutoConfiguration::class.java,
        ),
      )
      .withPropertyValues(
        "bugtracking.shutdownTimeoutMillis=0",
        "bugtracking.sessionFlushTimeoutMillis=0",
        "bugtracking.flushTimeoutMillis=0",
        "bugtracking.readTimeoutMillis=50",
        "bugtracking.connectionTimeoutMillis=50",
        "bugtracking.send-modules=false",
        "bugtracking.attach-stacktrace=false",
        "bugtracking.attach-threads=false",
        "bugtracking.enable-backpressure-handling=false",
        "bugtracking.enable-spotlight=false",
        "bugtracking.debug=false",
        "bugtracking.max-breadcrumbs=0",
      )

  private val contextRunner =
    baseContextRunner
      .withLog4j2CoreProvider()
      .withPropertyValues("bugtracking.logging.enabled=true")
      .withUserConfiguration(NoOpTransportConfiguration::class.java)

  private val dsnOnlyRunner =
    baseContextRunner
      .withLog4j2CoreProvider()
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(NoOpTransportConfiguration::class.java)

  private val dsnEnabledRunner = dsnOnlyRunner.withPropertyValues("bugtracking.logging.enabled=true")

  // Hide the Log4j2 Core provider so LogManager uses the Log4j-to-SLF4J bridge.
  private val log4j2BridgeDsnEnabledRunner =
    baseContextRunner
      .withClassLoader(FilteredClassLoader("org.apache.logging.log4j.core.impl.Log4jProvider"))
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.logging.enabled=true")
      .withUserConfiguration(NoOpTransportConfiguration::class.java)

  private val originalLogManagerFactory = LogManager.getFactory()

  // Log4j2 holds LoggerContexts weakly, so a GC during context startup would replace this one
  // (and drop appenders added by a test) unless the test keeps it reachable.
  private lateinit var loggerContext: LoggerContext

  private val configuration
    get() = loggerContext.configuration

  private val rootLogger
    get() = configuration.rootLogger

  @BeforeTest
  fun `reset Log4j2 context`() {
    useLog4j2Core()
    resetLog4j2Context()
    loggerContext = LogManager.getContext(false) as LoggerContext
  }

  @AfterTest
  fun `restore Log4j2 context`() {
    useLog4j2Core()
    resetLog4j2Context()
    LogManager.setFactory(originalLogManagerFactory)
  }

  @Test
  fun `does not configure BugTrackAppender when auto-configuration dsn is not set`() {
    contextRunner.run { assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).isEmpty() }
  }

  @Test
  fun `does not configure BugTrackAppender when logging is not enabled`() {
    dsnOnlyRunner.run { assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).isEmpty() }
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
        val fooBarLogger = configuration.getLoggerConfig("foo.bar")
        val bazLogger = configuration.getLoggerConfig("baz")

        assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).hasSize(0)
        assertThat(fooBarLogger.getAppenders(BugTrackAppender::class.java)).hasSize(1)
        assertThat(bazLogger.getAppenders(BugTrackAppender::class.java)).hasSize(1)
      }
  }

  @Test
  fun `configures BugTrackAppender for descendant logger with additivity disabled`() {
    val loggerConfig = LoggerConfig("com.example", null, false)
    configuration.addLogger("com.example", loggerConfig)
    loggerContext.updateLoggers(configuration)

    dsnEnabledRunner
      .withPropertyValues("bugtracking.logging.loggers[0]=ROOT", "bugtracking.logging.loggers[1]=com.example")
      .run {
        assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).hasSize(1)
        assertThat(
            configuration.getLoggerConfig("com.example").getAppenders(BugTrackAppender::class.java),
          )
          .hasSize(1)
      }
  }

  @Test
  fun `configures BugTrackAppender for none of the loggers if so configured`() {
    dsnEnabledRunner.withPropertyValues("bugtracking.logging.loggers=").run {
      val fooBarLogger = configuration.getLoggerConfig("foo.bar")
      val bazLogger = configuration.getLoggerConfig("baz")

      assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).hasSize(0)
      assertThat(fooBarLogger.getAppenders(BugTrackAppender::class.java)).hasSize(0)
      assertThat(bazLogger.getAppenders(BugTrackAppender::class.java)).hasSize(0)
    }
  }

  @Test
  fun `does not overwrite Spring Boot BugTrack options`() {
    dsnEnabledRunner.withPropertyValues("bugtracking.environment=boot-env").run {
      assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).hasSize(1)
      assertThat(ScopesAdapter.getInstance().options.environment).isEqualTo("boot-env")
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
    dsnEnabledRunner.withPropertyValues("bugtracking.logging.enabled=false").run {
      assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).isEmpty()
    }
  }

  @Test
  fun `does not configure BugTrackAppender when appender is already configured`() {
    val bugtrackingAppender =
      BugTrackAppender(
        "customAppender",
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        com.ciplnew.bugtracking.ScopesAdapter.getInstance(),
        null,
      )
    bugtrackingAppender.start()
    configuration.addAppender(bugtrackingAppender)
    rootLogger.addAppender(bugtrackingAppender, null, null)
    loggerContext.updateLoggers()

    dsnEnabledRunner.run {
      val appenders = rootLogger.getAppenders(BugTrackAppender::class.java)
      assertThat(appenders).hasSize(1)
      assertThat(appenders.first().name).isEqualTo("customAppender")
    }
  }

  @Test
  fun `does not configure BugTrackAppender when active Log4j2 context is not Log4j2 Core`() {
    val logbackLogger = LoggerFactory.getLogger(BugTrackLog4j2Initializer::class.java) as Logger
    val listAppender = ListAppender<ILoggingEvent>()
    listAppender.start()
    logbackLogger.addAppender(listAppender)

    try {
      useSlf4jBridge()
      log4j2BridgeDsnEnabledRunner.run {
        assertThat(listAppender.list.map { it.formattedMessage }).anyMatch {
          it.contains("BugTrack Log4j2 appender was not configured")
        }
      }
    } finally {
      logbackLogger.detachAppender(listAppender)
      listAppender.stop()
    }
  }

  @Test
  fun `does not configure BugTrackAppender when log4j2 is not on the classpath`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.logging.enabled=true")
      .withClassLoader(FilteredClassLoader(LoggerContext::class.java))
      .run { assertThat(rootLogger.getAppenders(BugTrackAppender::class.java)).isEmpty() }
  }

  @Test
  fun `does not configure BugTrackAppender when bugtracking-log4j2 module is not on the classpath`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.logging.enabled=true")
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

fun <T> org.apache.logging.log4j.core.config.LoggerConfig.getAppenders(
  clazz: Class<T>,
): List<Appender> {
  return this.appenders.values.filter { it.javaClass == clazz }
}

private fun ApplicationContextRunner.withLog4j2CoreProvider(): ApplicationContextRunner =
  // Hide the Log4j-to-SLF4J provider so LogManager uses Log4j2 Core in these tests.
  withClassLoader(FilteredClassLoader("org.apache.logging.slf4j"))

private fun useLog4j2Core() {
  LogManager.setFactory(org.apache.logging.log4j.core.impl.Log4jContextFactory())
}

private fun useSlf4jBridge() {
  val factory =
    Class.forName("org.apache.logging.slf4j.SLF4JLoggerContextFactory")
      .getDeclaredConstructor()
      .newInstance() as org.apache.logging.log4j.spi.LoggerContextFactory
  LogManager.setFactory(factory)
}

private fun resetLog4j2Context() {
  val loggerContext = LogManager.getContext(false) as? LoggerContext ?: return
  loggerContext.reconfigure(DefaultConfiguration())
}
