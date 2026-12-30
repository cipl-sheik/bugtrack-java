package com.ciplnew.bugtracking.spring.boot.jakarta

import com.acme.MainBootClass
import io.opentelemetry.api.OpenTelemetry
import com.ciplnew.bugtracking.AsyncHttpTransportFactory
import com.ciplnew.bugtracking.Breadcrumb
import com.ciplnew.bugtracking.DataCategory
import com.ciplnew.bugtracking.EventProcessor
import com.ciplnew.bugtracking.FilterString
import com.ciplnew.bugtracking.Hint
import com.ciplnew.bugtracking.IContinuousProfiler
import com.ciplnew.bugtracking.IProfileConverter
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ITransportFactory
import com.ciplnew.bugtracking.Integration
import com.ciplnew.bugtracking.KeyValueCollectionBehavior
import com.ciplnew.bugtracking.NoOpContinuousProfiler
import com.ciplnew.bugtracking.NoOpProfileConverter
import com.ciplnew.bugtracking.NoOpTransportFactory
import com.ciplnew.bugtracking.ProfileLifecycle
import com.ciplnew.bugtracking.SamplingContext
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackEnvelope
import com.ciplnew.bugtracking.BugTrackEvent
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackLogEvent
import com.ciplnew.bugtracking.BugTrackMetricsEvent
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.asyncprofiler.profiling.JavaContinuousProfiler
import com.ciplnew.bugtracking.asyncprofiler.provider.AsyncProfilerProfileConverterProvider
import com.ciplnew.bugtracking.checkEvent
import com.ciplnew.bugtracking.clientreport.DiscardReason
import com.ciplnew.bugtracking.opentelemetry.BugTrackAutoConfigurationCustomizerProvider
import com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker
import com.ciplnew.bugtracking.protocol.BugTrackTransaction
import com.ciplnew.bugtracking.protocol.User
import com.ciplnew.bugtracking.quartz.BugTrackJobListener
import com.ciplnew.bugtracking.spring.jakarta.ContextTagsEventProcessor
import com.ciplnew.bugtracking.spring.jakarta.HttpServletRequestBugTrackUserProvider
import com.ciplnew.bugtracking.spring.jakarta.BugTrackExceptionResolver
import com.ciplnew.bugtracking.spring.jakarta.BugTrackUserFilter
import com.ciplnew.bugtracking.spring.jakarta.BugTrackUserProvider
import com.ciplnew.bugtracking.spring.jakarta.SpringProfilesEventProcessor
import com.ciplnew.bugtracking.spring.jakarta.SpringSecurityBugTrackUserProvider
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTracingFilter
import com.ciplnew.bugtracking.spring.jakarta.tracing.SpringServletTransactionNameProvider
import com.ciplnew.bugtracking.spring.jakarta.tracing.TransactionNameProvider
import com.ciplnew.bugtracking.transport.ITransport
import com.ciplnew.bugtracking.transport.ITransportGate
import com.ciplnew.bugtracking.transport.apache.ApacheHttpClientTransportFactory
import jakarta.servlet.Filter
import java.io.File
import java.lang.RuntimeException
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.aspectj.lang.ProceedingJoinPoint
import org.assertj.core.api.Assertions.assertThat
import org.mockito.internal.util.MockUtil.isMock
import org.mockito.kotlin.after
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.timeout
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException
import org.quartz.JobListener
import org.quartz.Scheduler
import org.quartz.core.QuartzScheduler
import org.slf4j.MDC
import org.springframework.aop.support.NameMatchMethodPointcut
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration
import org.springframework.boot.autoconfigure.quartz.QuartzAutoConfiguration
import org.springframework.boot.autoconfigure.quartz.SchedulerFactoryBeanCustomizer
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration
import org.springframework.boot.context.annotation.UserConfigurations
import org.springframework.boot.info.GitProperties
import org.springframework.boot.test.context.FilteredClassLoader
import org.springframework.boot.test.context.assertj.ApplicationContextAssert
import org.springframework.boot.test.context.runner.WebApplicationContextRunner
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.ApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.scheduling.quartz.SchedulerFactoryBean
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestTemplate
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.servlet.HandlerExceptionResolver

class BugTrackAutoConfigurationTest {

  // Base context runner with performance optimizations
  private val baseContextRunner =
    WebApplicationContextRunner()
      .withConfiguration(
        AutoConfigurations.of(
          BugTrackAutoConfiguration::class.java,
          WebMvcAutoConfiguration::class.java,
          BugTrackProfilerAutoConfiguration::class.java,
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

  // Specialized context runners for different test categories
  private val dsnEnabledRunner =
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(
        NoOpTransportConfiguration::class.java,
      ) // Use no-op transport to avoid network calls

  private val tracingEnabledRunner =
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.traces-sample-rate=1.0")
      .withUserConfiguration(
        NoOpTransportConfiguration::class.java,
      ) // Use no-op transport to avoid network calls

  @Test
  fun `scopes is not created when auto-configuration dsn is not set`() {
    contextRunner.run { assertThat(it).doesNotHaveBean(IScopes::class.java) }
  }

  @Test
  fun `scopes is created when dsn is provided`() {
    dsnEnabledRunner.run { assertThat(it).hasSingleBean(IScopes::class.java) }
  }

  @Test
  fun `OptionsConfiguration is created if custom one with name bugtrackingOptionsConfiguration is not provided`() {
    dsnEnabledRunner.run { assertThat(it).hasSingleBean(BugTrack.OptionsConfiguration::class.java) }
  }

  @Test
  fun `OptionsConfiguration with name bugtrackingOptionsConfiguration is created if another one with different name is provided`() {
    dsnEnabledRunner
      .withUserConfiguration(CustomOptionsConfigurationConfiguration::class.java)
      .run {
        assertThat(it).getBeans(BugTrack.OptionsConfiguration::class.java).hasSize(2)
        assertThat(it)
          .getBean("bugtrackingOptionsConfiguration")
          .isNotNull()
          .isInstanceOf(BugTrack.OptionsConfiguration::class.java)
        assertThat(it)
          .getBean("customOptionsConfiguration")
          .isNotNull()
          .isInstanceOf(BugTrack.OptionsConfiguration::class.java)
      }
  }

  @Test
  fun `bugtrackingOptionsConfiguration bean is configured before custom OptionsConfiguration`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomOptionsConfigurationConfiguration::class.java)
      .run {
        val options = it.getBean(BugTrackOptions::class.java)
        assertThat(options.beforeSend).isNull()
      }
  }

  @Test
  fun `OptionsConfiguration is not created if custom one with name bugtrackingOptionsConfiguration is provided`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(OverridingOptionsConfigurationConfiguration::class.java)
      .run {
        assertThat(it).hasSingleBean(BugTrack.OptionsConfiguration::class.java)
        assertThat(
            it.getBean(BugTrack.OptionsConfiguration::class.java, "customOptionsConfiguration"),
          )
          .isNotNull
      }
  }

  @Test
  fun `GraphQL specification error type filtering is disabled by default`() {
    dsnEnabledRunner.run {
      assertThat(
          it.getBean(BugTrackProperties::class.java).graphql.isEnableSpecificationErrorTypeFiltering,
        )
        .isFalse()
    }
  }

  @Test
  fun `GraphQL specification error type filtering property is applied`() {
    listOf(false, true).forEach { enabled ->
      dsnEnabledRunner
        .withPropertyValues("bugtracking.graphql.enable-specification-error-type-filtering=$enabled")
        .run {
          assertThat(
              it
                .getBean(BugTrackProperties::class.java)
                .graphql
                .isEnableSpecificationErrorTypeFiltering,
            )
            .isEqualTo(enabled)
        }
    }
  }

  @Test
  fun `properties are applied to BugTrackOptions`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.read-timeout-millis=10",
        "bugtracking.shutdown-timeout-millis=20",
        "bugtracking.flush-timeout-millis=30",
        "bugtracking.debug=true",
        "bugtracking.diagnostic-level=INFO",
        "bugtracking.bugtracking-client-name=my-client",
        "bugtracking.max-breadcrumbs=100",
        "bugtracking.release=1.0.3",
        "bugtracking.environment=production",
        "bugtracking.sample-rate=0.2",
        "bugtracking.in-app-includes=org.springframework,com.myapp",
        "bugtracking.in-app-excludes=org.jboss,com.microsoft",
        "bugtracking.dist=my-dist",
        "bugtracking.attach-threads=true",
        "bugtracking.attach-stacktrace=true",
        "bugtracking.server-name=host-001",
        "bugtracking.exception-resolver-order=100",
        "bugtracking.proxy.host=example.proxy.com",
        "bugtracking.proxy.port=8090",
        "bugtracking.proxy.user=proxy-user",
        "bugtracking.proxy.pass=proxy-pass",
        "bugtracking.traces-sample-rate=0.3",
        "bugtracking.tags.tag1=tag1-value",
        "bugtracking.tags.tag2=tag2-value",
        "bugtracking.ignored-exceptions-for-type=java.lang.RuntimeException,java.lang.IllegalStateException,com.ciplnew.bugtracking.BugTrack",
        "bugtracking.trace-propagation-targets=localhost,^(http|https)://api\\..*\$",
        "bugtracking.enabled=false",
        "bugtracking.send-modules=false",
        "bugtracking.ignored-checkins=slug1,slugB",
        "bugtracking.ignored-errors=Some error,Another .*",
        "bugtracking.ignored-transactions=transactionName1,transactionNameB",
        "bugtracking.enable-backpressure-handling=false",
        "bugtracking.enable-database-transaction-tracing=true",
        "bugtracking.enable-spotlight=true",
        "bugtracking.spotlight-connection-url=http://local.bugtracking.io:1234",
        "bugtracking.force-init=true",
        "bugtracking.global-hub-mode=true",
        "bugtracking.capture-open-telemetry-events=true",
        "bugtracking.cron.default-checkin-margin=10",
        "bugtracking.cron.default-max-runtime=30",
        "bugtracking.cron.default-timezone=America/New_York",
        "bugtracking.cron.default-failure-issue-threshold=40",
        "bugtracking.cron.default-recovery-threshold=50",
        "bugtracking.logs.enabled=true",
        "bugtracking.profile-session-sample-rate=1.0",
        "bugtracking.profiling-traces-dir-path=tmp/bugtracking/profiling-traces",
        "bugtracking.profile-lifecycle=TRACE",
        "bugtracking.strict-trace-continuation=true",
        "bugtracking.org-id=12345",
      )
      .run {
        val options = it.getBean(BugTrackProperties::class.java)
        assertThat(options.readTimeoutMillis).isEqualTo(10)
        assertThat(options.shutdownTimeoutMillis).isEqualTo(20)
        assertThat(options.flushTimeoutMillis).isEqualTo(30)
        assertThat(options.isDebug).isTrue()
        assertThat(options.diagnosticLevel).isEqualTo(BugTrackLevel.INFO)
        assertThat(options.maxBreadcrumbs).isEqualTo(100)
        assertThat(options.release).isEqualTo("1.0.3")
        assertThat(options.environment).isEqualTo("production")
        assertThat(options.sampleRate).isEqualTo(0.2)
        assertThat(options.inAppIncludes).containsOnly("org.springframework", "com.myapp")
        assertThat(options.inAppExcludes).containsOnly("com.microsoft", "org.jboss")
        assertThat(options.dist).isEqualTo("my-dist")
        assertThat(options.isAttachThreads).isEqualTo(true)
        assertThat(options.isAttachStacktrace).isEqualTo(true)
        assertThat(options.serverName).isEqualTo("host-001")
        assertThat(options.exceptionResolverOrder).isEqualTo(100)
        assertThat(options.proxy).isNotNull
        assertThat(options.proxy!!.host).isEqualTo("example.proxy.com")
        assertThat(options.proxy!!.port).isEqualTo("8090")
        assertThat(options.proxy!!.user).isEqualTo("proxy-user")
        assertThat(options.proxy!!.pass).isEqualTo("proxy-pass")
        assertThat(options.tracesSampleRate).isEqualTo(0.3)
        assertThat(options.tags)
          .containsEntry("tag1", "tag1-value")
          .containsEntry("tag2", "tag2-value")
        assertThat(options.ignoredExceptionsForType)
          .containsOnly(RuntimeException::class.java, IllegalStateException::class.java)
        assertThat(options.tracePropagationTargets)
          .containsOnly("localhost", "^(http|https)://api\\..*\$")
        assertThat(options.isEnabled).isEqualTo(false)
        assertThat(options.isSendModules).isEqualTo(false)
        assertThat(options.ignoredCheckIns)
          .containsOnly(FilterString("slug1"), FilterString("slugB"))
        assertThat(options.ignoredErrors)
          .containsOnly(FilterString("Some error"), FilterString("Another .*"))
        assertThat(options.ignoredTransactions)
          .containsOnly(FilterString("transactionName1"), FilterString("transactionNameB"))
        assertThat(options.isEnableBackpressureHandling).isEqualTo(false)
        assertThat(options.isEnableDatabaseTransactionTracing).isEqualTo(true)
        assertThat(options.isForceInit).isEqualTo(true)
        assertThat(options.isGlobalHubMode).isEqualTo(true)
        assertThat(options.isCaptureOpenTelemetryEvents).isEqualTo(true)
        assertThat(options.isEnableSpotlight).isEqualTo(true)
        assertThat(options.spotlightConnectionUrl).isEqualTo("http://local.bugtracking.io:1234")
        assertThat(options.cron).isNotNull
        assertThat(options.cron!!.defaultCheckinMargin).isEqualTo(10L)
        assertThat(options.cron!!.defaultMaxRuntime).isEqualTo(30L)
        assertThat(options.cron!!.defaultTimezone).isEqualTo("America/New_York")
        assertThat(options.cron!!.defaultFailureIssueThreshold).isEqualTo(40L)
        assertThat(options.cron!!.defaultRecoveryThreshold).isEqualTo(50L)
        assertThat(options.logs.isEnabled).isEqualTo(true)
        assertThat(options.profileSessionSampleRate).isEqualTo(1.0)
        assertThat(options.profilingTracesDirPath)
          .startsWith(File("tmp/bugtracking/profiling-traces").absolutePath)
        assertThat(options.profileLifecycle).isEqualTo(ProfileLifecycle.TRACE)
        assertThat(options.isStrictTraceContinuation).isEqualTo(true)
        assertThat(options.orgId).isEqualTo("12345")
      }
  }

  @Test
  fun `data collection properties are applied to BugTrackOptions`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.data-collection.cookies.mode=off",
        "bugtracking.data-collection.url-query-params.mode=allow-list",
        "bugtracking.data-collection.url-query-params.terms=page,sort",
        "bugtracking.data-collection.http-headers.request.mode=deny-list",
        "bugtracking.data-collection.http-headers.request.terms=forwarded,-ip",
        "bugtracking.data-collection.http-headers.response.mode=allow-list",
        "bugtracking.data-collection.http-headers.response.terms=content-type,x-request-id",
        "bugtracking.data-collection.file-paths=false",
      )
      .run {
        val dataCollection = it.getBean(BugTrackProperties::class.java).dataCollection
        assertThat(dataCollection.cookies!!.mode).isEqualTo(KeyValueCollectionBehavior.Mode.OFF)
        assertThat(dataCollection.urlQueryParams!!.mode)
          .isEqualTo(KeyValueCollectionBehavior.Mode.ALLOW_LIST)
        assertThat(dataCollection.urlQueryParams!!.terms).containsExactly("page", "sort")
        assertThat(dataCollection.httpHeaders.request!!.mode)
          .isEqualTo(KeyValueCollectionBehavior.Mode.DENY_LIST)
        assertThat(dataCollection.httpHeaders.request!!.terms).containsExactly("forwarded", "-ip")
        assertThat(dataCollection.httpHeaders.response!!.mode)
          .isEqualTo(KeyValueCollectionBehavior.Mode.ALLOW_LIST)
        assertThat(dataCollection.httpHeaders.response!!.terms)
          .containsExactly("content-type", "x-request-id")
        assertThat(dataCollection.filePaths).isFalse()
      }
  }

  @Test
  fun `when tracePropagationTargets are not set, default is returned`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      val options = it.getBean(BugTrackProperties::class.java)
      assertThat(options.tracePropagationTargets).isNotNull().containsOnly(".*")
    }
  }

  @Test
  fun `when tracePropagationTargets property is set to empty list, empty list is returned`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.trace-propagation-targets=",
      )
      .run {
        val options = it.getBean(BugTrackProperties::class.java)
        assertThat(options.tracePropagationTargets).isNotNull().isEmpty()
      }
  }

  @Test
  fun `when traces sample rate is set to null and tracing is enabled, traces sample rate should be set to 0`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      val options = it.getBean(BugTrackProperties::class.java)
      assertThat(options.tracesSampleRate).isNull()
    }
  }

  @Test
  fun `when traces sample rate is set to a value and tracing is enabled, traces sample rate should not be overwritten`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.traces-sample-rate=0.3")
      .run {
        val options = it.getBean(BugTrackProperties::class.java)
        assertThat(options.tracesSampleRate).isNotNull().isEqualTo(0.3)
      }
  }

  @Test
  fun `sets bugtrackingClientName property on BugTrackOptions`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it.getBean(BugTrackOptions::class.java).bugtrackingClientName)
        .isEqualTo("bugtracking.java.spring-boot.jakarta/${BuildConfig.VERSION_NAME}")
    }
  }

  @Test
  fun `sets SDK version on sent events`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(MockTransportConfiguration::class.java)
      .run {
        BugTrack.captureMessage("Some message")
        val transport = it.getBean(ITransport::class.java)
        verify(transport)
          .send(
            checkEvent { event ->
              assertThat(event.sdk).isNotNull
              val sdk = event.sdk!!
              assertThat(sdk.version).isEqualTo(BuildConfig.VERSION_NAME)
              assertThat(sdk.name).isEqualTo(BuildConfig.BUGTRACK_SPRING_BOOT_JAKARTA_SDK_NAME)
              assertThat(sdk.packageSet).anyMatch { pkg ->
                pkg.name == "maven:io.github.cipl-sheik:bugtracking-spring-boot" &&
                  pkg.version == BuildConfig.VERSION_NAME
              }
              assertTrue(sdk.integrationSet.contains("SpringBoot3"))
            },
            anyOrNull(),
          )
      }
  }

  @Test
  fun `registers beforeSendCallback on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomBeforeSendCallbackConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).beforeSend)
          .isInstanceOf(CustomBeforeSendCallback::class.java)
      }
  }

  @Test
  fun `registers beforeSendTransactionCallback on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomBeforeSendTransactionCallbackConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).beforeSendTransaction)
          .isInstanceOf(CustomBeforeSendTransactionCallback::class.java)
      }
  }

  @Test
  fun `registers logs beforeSendCallback on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomBeforeSendLogsCallbackConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).logs.beforeSend)
          .isInstanceOf(CustomBeforeSendLogsCallback::class.java)
      }
  }

  @Test
  fun `registers metrics beforeSendCallback on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomBeforeSendMetricCallbackConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).metrics.beforeSend)
          .isInstanceOf(CustomBeforeSendMetricCallback::class.java)
      }
  }

  @Test
  fun `registers beforeBreadcrumbCallback on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomBeforeBreadcrumbCallbackConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).beforeBreadcrumb)
          .isInstanceOf(CustomBeforeBreadcrumbCallback::class.java)
      }
  }

  @Test
  fun `registers onDiscardCallback on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomOnDiscardCallbackConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).onDiscard)
          .isInstanceOf(CustomOnDiscardCallback::class.java)
      }
  }

  @Test
  fun `registers event processor on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomEventProcessorConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).eventProcessors).anyMatch { processor ->
          processor.javaClass == CustomEventProcessor::class.java
        }
      }
  }

  @Test
  fun `registers transport gate on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomTransportGateConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).transportGate)
          .isInstanceOf(CustomTransportGate::class.java)
      }
  }

  @Test
  fun `registers custom integration on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomIntegration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).integrations).anyMatch { integration ->
          integration.javaClass == CustomIntegration::class.java
        }
      }
  }

  @Test
  fun `sets release on BugTrackEvents if Git integration is configured`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(
        MockTransportConfiguration::class.java,
        MockGitPropertiesConfiguration::class.java,
      )
      .run {
        BugTrack.captureMessage("Some message")
        val transport = it.getBean(ITransport::class.java)
        verify(transport)
          .send(
            checkEvent { event -> assertThat(event.release).isEqualTo("git-commit-id") },
            anyOrNull(),
          )
      }
  }

  @Test
  fun `sets custom release on BugTrackEvents if release property is set and Git integration is configured`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.release=my-release")
      .withUserConfiguration(
        MockTransportConfiguration::class.java,
        MockGitPropertiesConfiguration::class.java,
      )
      .run {
        BugTrack.captureMessage("Some message")
        val transport = it.getBean(ITransport::class.java)

        verify(transport)
          .send(
            checkEvent { event -> assertThat(event.release).isEqualTo("my-release") },
            anyOrNull(),
          )
      }
  }

  @Test
  fun `sets inAppIncludes on BugTrackOptions from a class annotated with @SpringBootApplication`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(MainBootClass::class.java)
      .run {
        assertThat(it.getBean(BugTrackProperties::class.java).inAppIncludes).containsOnly("com.acme")
      }
  }

  @Test
  fun `when custom BugTrackUserProvider bean is configured, it's added after HttpServletRequestBugTrackUserProvider`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.send-default-pii=true")
      .withConfiguration(UserConfigurations.of(BugTrackUserProviderConfiguration::class.java))
      .run {
        val userProviders = it.getBugTrackUserProviders()
        assertEquals(3, userProviders.size)
        assertTrue(userProviders[0] is HttpServletRequestBugTrackUserProvider)
        assertTrue(userProviders[1] is SpringSecurityBugTrackUserProvider)
        assertTrue(userProviders[2] is CustomBugTrackUserProvider)
      }
  }

  @Test
  fun `when custom BugTrackUserProvider bean with higher order is configured, it's added before HttpServletRequestBugTrackUserProvider`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.send-default-pii=true")
      .withConfiguration(
        UserConfigurations.of(BugTrackHighestOrderUserProviderConfiguration::class.java),
      )
      .run {
        val userProviders = it.getBugTrackUserProviders()
        assertEquals(3, userProviders.size)
        assertTrue(userProviders[0] is CustomBugTrackUserProvider)
        assertTrue(userProviders[1] is HttpServletRequestBugTrackUserProvider)
        assertTrue(userProviders[2] is SpringSecurityBugTrackUserProvider)
      }
  }

  @Test
  fun `when Spring Security is not on the classpath, SpringSecurityBugTrackUserProvider is not configured`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.send-default-pii=true")
      .withClassLoader(FilteredClassLoader(SecurityContextHolder::class.java))
      .run { ctx ->
        val userProviders = ctx.getBugTrackUserProviders()
        assertTrue(userProviders.isNotEmpty())
        userProviders.forEach { assertFalse(it is SpringSecurityBugTrackUserProvider) }
      }
  }

  @Test
  fun `when Spring MVC is not on the classpath, BugTrackExceptionResolver is not configured`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.send-default-pii=true")
      .withClassLoader(FilteredClassLoader(HandlerExceptionResolver::class.java))
      .run { assertThat(it).doesNotHaveBean(BugTrackExceptionResolver::class.java) }
  }

  @Test
  fun `when Spring MVC is not on the classpath, fallback TransactionNameProvider is configured`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.send-default-pii=true")
      .withClassLoader(FilteredClassLoader(HandlerExceptionResolver::class.java))
      .run {
        assertThat(it.getBean(TransactionNameProvider::class.java))
          .isInstanceOf(SpringServletTransactionNameProvider::class.java)
      }
  }

  @Test
  fun `when tracing is enabled, creates tracing filter`() {
    tracingEnabledRunner.run { assertThat(it).hasBean("bugtrackingTracingFilter") }
  }

  @Test
  fun `when traces sample rate is set, creates tracing filter`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.traces-sample-rate=0.2")
      .run { assertThat(it).hasBean("bugtrackingTracingFilter") }
  }

  @Test
  fun `when traces sample rate is set to 0, creates tracing filter`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.traces-sample-rate=0.0")
      .run { assertThat(it).hasBean("bugtrackingTracingFilter") }
  }

  @Test
  fun `when custom traces sampler callback is registered, creates tracing filter`() {
    contextRunner
      .withUserConfiguration(CustomTracesSamplerCallbackConfiguration::class.java)
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .run { assertThat(it).hasBean("bugtrackingTracingFilter") }
  }

  @Test
  fun `creates tracing filter`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it).hasBean("bugtrackingTracingFilter")
    }
  }

  @Test
  fun `when tracing is enabled and bugtrackingTracingFilter already exists, does not create tracing filter`() {
    tracingEnabledRunner.withUserConfiguration(CustomBugTrackTracingFilter::class.java).run {
      assertThat(it).hasBean("bugtrackingTracingFilter")
      val filter = it.getBean("bugtrackingTracingFilter")

      if (filter is FilterRegistrationBean<*>) {
        assertThat(filter.filter).isNotInstanceOf(BugTrackTracingFilter::class.java)
      } else {
        assertThat(filter).isNotInstanceOf(BugTrackTracingFilter::class.java)
      }
    }
  }

  @Test
  fun `creates AOP beans to support @BugTrackCaptureExceptionParameter`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it).hasBugTrackExceptionParameterAdviceBeans()
    }
  }

  @Test
  fun `does not create AOP beans to support @BugTrackCaptureExceptionParameter if AOP class is missing`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(ProceedingJoinPoint::class.java))
      .run { assertThat(it).doesNotHaveBugTrackExceptionParameterAdviceBeans() }
  }

  @Test
  fun `when tracing is enabled creates AOP beans to support @BugTrackTransaction`() {
    tracingEnabledRunner.run { assertThat(it).hasBugTrackTransactionBeans() }
  }

  @Test
  fun `when traces sample rate is set to 0, creates AOP beans to support @BugTrackTransaction`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.traces-sample-rate=0.0")
      .run { assertThat(it).hasBugTrackTransactionBeans() }
  }

  @Test
  fun `when custom traces sampler callback is registered, creates AOP beans to support @BugTrackTransaction`() {
    contextRunner
      .withUserConfiguration(CustomTracesSamplerCallbackConfiguration::class.java)
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .run { assertThat(it).hasBugTrackTransactionBeans() }
  }

  @Test
  fun `when tracing is disabled, does not create AOP beans to support @BugTrackTransaction`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it).doesNotHaveBugTrackTransactionBeans()
    }
  }

  @Test
  fun `when Spring AOP is not on the classpath, does not create AOP beans to support @BugTrackTransaction`() {
    tracingEnabledRunner.withClassLoader(FilteredClassLoader(ProceedingJoinPoint::class.java)).run {
      assertThat(it).doesNotHaveBugTrackTransactionBeans()
    }
  }

  @Test
  fun `when tracing is enabled and custom bugtrackingTransactionPointcut is provided, bugtrackingTransactionPointcut bean is not created`() {
    tracingEnabledRunner
      .withUserConfiguration(CustomBugTrackPerformancePointcutConfiguration::class.java)
      .run {
        assertThat(it).hasBean("bugtrackingTransactionPointcut")
        val pointcut = it.getBean("bugtrackingTransactionPointcut")
        assertThat(pointcut).isInstanceOf(NameMatchMethodPointcut::class.java)
      }
  }

  @Test
  fun `when tracing is enabled creates AOP beans to support @BugTrackSpan`() {
    tracingEnabledRunner.run { assertThat(it).hasBugTrackSpanBeans() }
  }

  @Test
  fun `when traces sample rate is set to 0, creates AOP beans to support @BugTrackSpan`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.traces-sample-rate=0.0")
      .run { assertThat(it).hasBugTrackSpanBeans() }
  }

  @Test
  fun `when custom traces sampler callback is registered, creates AOP beans to support @BugTrackSpan`() {
    contextRunner
      .withUserConfiguration(CustomTracesSamplerCallbackConfiguration::class.java)
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .run { assertThat(it).hasBugTrackSpanBeans() }
  }

  @Test
  fun `when tracing is disabled, does not create AOP beans to support @Span`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it).doesNotHaveBugTrackSpanBeans()
    }
  }

  @Test
  fun `when Spring AOP is not on the classpath, does not create AOP beans to support @BugTrackSpan`() {
    tracingEnabledRunner.withClassLoader(FilteredClassLoader(ProceedingJoinPoint::class.java)).run {
      assertThat(it).doesNotHaveBugTrackSpanBeans()
    }
  }

  @Test
  fun `when tracing is enabled and custom bugtrackingSpanPointcut is provided, bugtrackingSpanPointcut bean is not created`() {
    tracingEnabledRunner
      .withUserConfiguration(CustomBugTrackPerformancePointcutConfiguration::class.java)
      .run {
        assertThat(it).hasBean("bugtrackingSpanPointcut")
        val pointcut = it.getBean("bugtrackingSpanPointcut")
        assertThat(pointcut).isInstanceOf(NameMatchMethodPointcut::class.java)
      }
  }

  @Test
  fun `when tracing is enabled and RestTemplate is on the classpath, BugTrackSpanRestTemplateCustomizer bean is created`() {
    tracingEnabledRunner.run {
      assertThat(it).hasSingleBean(BugTrackSpanRestTemplateCustomizer::class.java)
    }
  }

  @Test
  fun `when tracing is enabled and RestTemplate is not on the classpath, BugTrackSpanRestTemplateCustomizer bean is not created`() {
    tracingEnabledRunner.withClassLoader(FilteredClassLoader(RestTemplate::class.java)).run {
      assertThat(it).doesNotHaveBean(BugTrackSpanRestTemplateCustomizer::class.java)
    }
  }

  @Test
  fun `when tracing is enabled and RestClient is on the classpath, BugTrackSpanRestClientCustomizer bean is created`() {
    tracingEnabledRunner.run {
      assertThat(it).hasSingleBean(BugTrackSpanRestClientCustomizer::class.java)
    }
  }

  @Test
  fun `when tracing is enabled and RestClient is not on the classpath, BugTrackSpanRestClientCustomizer bean is not created`() {
    tracingEnabledRunner.withClassLoader(FilteredClassLoader(RestClient::class.java)).run {
      assertThat(it).doesNotHaveBean(BugTrackSpanRestClientCustomizer::class.java)
    }
  }

  @Test
  fun `when tracing is enabled and WebClient is on the classpath, BugTrackSpanWebClientCustomizer bean is created`() {
    tracingEnabledRunner.run {
      assertThat(it).hasSingleBean(BugTrackSpanWebClientCustomizer::class.java)
    }
  }

  @Test
  fun `when tracing is enabled and WebClient is not on the classpath, BugTrackSpanWebClientCustomizer bean is not created`() {
    tracingEnabledRunner.withClassLoader(FilteredClassLoader(WebClient::class.java)).run {
      assertThat(it).doesNotHaveBean(BugTrackSpanWebClientCustomizer::class.java)
    }
  }

  @Test
  fun `registers tracesSamplerCallback on BugTrackOptions`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(CustomTracesSamplerCallbackConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).tracesSampler)
          .isInstanceOf(CustomTracesSamplerCallback::class.java)
      }
  }

  @Test
  fun `when bugtracking-apache-http-client-5 is on the classpath, creates apache transport factory`() {
    baseContextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it.getBean(BugTrackOptions::class.java).transportFactory)
        .isInstanceOf(ApacheHttpClientTransportFactory::class.java)
    }
  }

  @Test
  fun `when bugtracking-apache-http-client-5 is not on the classpath, does not create apache transport factory`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(ApacheHttpClientTransportFactory::class.java))
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).transportFactory)
          .isInstanceOf(AsyncHttpTransportFactory::class.java)
      }
  }

  @Test
  fun `when bugtracking-apache-http-client-5 is on the classpath and custom transport factory bean is set, does not create apache transport factory`() {
    baseContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(MockTransportConfiguration::class.java)
      .run {
        assertThat(it.getBean(BugTrackOptions::class.java).transportFactory)
          .isNotInstanceOf(ApacheHttpClientTransportFactory::class.java)
          .isNotInstanceOf(NoOpTransportFactory::class.java)
      }
  }

  @Test
  fun `when MDC is on the classpath, creates ContextTagsEventProcessor`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it).hasSingleBean(ContextTagsEventProcessor::class.java)
      val options = it.getBean(BugTrackOptions::class.java)
      assertThat(options.eventProcessors).anyMatch { processor ->
        processor.javaClass == ContextTagsEventProcessor::class.java
      }
    }
  }

  @Test
  fun `when MDC is not on the classpath, does not create ContextTagsEventProcessor`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(MDC::class.java))
      .run {
        assertThat(it).doesNotHaveBean(ContextTagsEventProcessor::class.java)
        val options = it.getBean(BugTrackOptions::class.java)
        assertThat(options.eventProcessors).noneMatch { processor ->
          processor.javaClass == ContextTagsEventProcessor::class.java
        }
      }
  }

  @Test
  fun `when AgentMarker is on the classpath and auto init off, runs BugTrackOpenTelemetryAgentWithoutAutoInitConfiguration`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.auto-init=false")
      .run {
        assertTrue(
          BugTrackIntegrationPackageStorage.getInstance()
            .integrations
            .contains("SpringBoot3OpenTelemetryAgentWithoutAutoInit"),
        )
      }
  }

  @Test
  fun `when AgentMarker is on the classpath and auto init on, does not run BugTrackOpenTelemetryAgentWithoutAutoInitConfiguration`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertFalse(
        BugTrackIntegrationPackageStorage.getInstance()
          .integrations
          .contains("SpringBoot3OpenTelemetryAgentWithoutAutoInit"),
      )
    }
  }

  @Test
  fun `when AgentMarker is not on the classpath and auto init off, does not run BugTrackOpenTelemetryAgentWithoutAutoInitConfiguration`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.auto-init=false")
      .withClassLoader(FilteredClassLoader(AgentMarker::class.java))
      .run {
        assertFalse(
          BugTrackIntegrationPackageStorage.getInstance()
            .integrations
            .contains("SpringBoot3OpenTelemetryAgentWithoutAutoInit"),
        )
      }
  }

  @Test
  fun `when AgentMarker is not on the classpath but OpenTelemetry is, runs SpringBoot3OpenTelemetryNoAgent`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(AgentMarker::class.java))
      .withUserConfiguration(OtelBeanConfig::class.java)
      .run {
        assertTrue(
          BugTrackIntegrationPackageStorage.getInstance()
            .integrations
            .contains("SpringBoot3OpenTelemetryNoAgent"),
        )
      }
  }

  @Test
  fun `when AgentMarker and OpenTelemetry are not on the classpath, does not run SpringBoot3OpenTelemetryNoAgent`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(AgentMarker::class.java, OpenTelemetry::class.java))
      .run {
        assertFalse(
          BugTrackIntegrationPackageStorage.getInstance()
            .integrations
            .contains("SpringBoot3OpenTelemetryNoAgent"),
        )
      }
  }

  @Test
  fun `when AgentMarker and BugTrackAutoConfigurationCustomizerProvider are not on the classpath, does not run SpringBoot3OpenTelemetryNoAgent`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(
        FilteredClassLoader(
          AgentMarker::class.java,
          BugTrackAutoConfigurationCustomizerProvider::class.java,
        ),
      )
      .withUserConfiguration(OtelBeanConfig::class.java)
      .run {
        assertFalse(
          BugTrackIntegrationPackageStorage.getInstance()
            .integrations
            .contains("SpringBoot3OpenTelemetryNoAgent"),
        )
      }
  }

  @Test
  fun `when AgentMarker is not on the classpath and auto init on, does not run BugTrackOpenTelemetryAgentWithoutAutoInitConfiguration`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(AgentMarker::class.java))
      .run {
        assertFalse(
          BugTrackIntegrationPackageStorage.getInstance()
            .integrations
            .contains("SpringBoot3OpenTelemetryAgentWithoutAutoInit"),
        )
      }
  }

  @Test
  fun `creates quartz config`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.enable-automatic-checkins=true",
      )
      .run { assertThat(it).hasSingleBean(SchedulerFactoryBeanCustomizer::class.java) }
  }

  @Test
  fun `does not create quartz config if quartz lib missing`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.enable-automatic-checkins=true",
      )
      .withClassLoader(FilteredClassLoader(QuartzScheduler::class.java))
      .run { assertThat(it).doesNotHaveBean(SchedulerFactoryBeanCustomizer::class.java) }
  }

  @Test
  fun `does not create quartz config if spring-quartz lib missing`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.enable-automatic-checkins=true",
      )
      .withClassLoader(FilteredClassLoader(SchedulerFactoryBean::class.java))
      .run { assertThat(it).doesNotHaveBean(SchedulerFactoryBeanCustomizer::class.java) }
  }

  @Test
  fun `does not create quartz config if bugtracking-quartz lib missing`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.enable-automatic-checkins=true",
      )
      .withClassLoader(FilteredClassLoader(BugTrackJobListener::class.java))
      .run { assertThat(it).doesNotHaveBean(SchedulerFactoryBeanCustomizer::class.java) }
  }

  @Test
  fun `does not create any graphql config if no bugtracking-graphql lib on classpath`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(
        FilteredClassLoader(
          com.ciplnew.bugtracking.graphql.BugTrackInstrumentation::class.java,
          com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation::class.java,
        ),
      )
      .run {
        assertThat(it).doesNotHaveBean(com.ciplnew.bugtracking.graphql.BugTrackInstrumentation::class.java)
        assertThat(it).doesNotHaveBean(com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation::class.java)
      }
  }

  @Test
  fun `bugtracking-graphql22 configuration takes precedence over bugtracking-graphql if both on classpath`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it).hasSingleBean(com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation::class.java)
      assertThat(it).doesNotHaveBean(com.ciplnew.bugtracking.graphql.BugTrackInstrumentation::class.java)
    }
  }

  @Test
  fun `bugtracking graphql configuration is created if graphql22 not on classpath`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation::class.java))
      .run {
        assertThat(it).hasSingleBean(com.ciplnew.bugtracking.graphql.BugTrackInstrumentation::class.java)
        assertThat(it).doesNotHaveBean(com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation::class.java)
      }
  }

  @Test
  fun `bugtracking graphql22 configuration is created if graphql not on classpath`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(com.ciplnew.bugtracking.graphql.BugTrackInstrumentation::class.java))
      .run {
        assertThat(it).doesNotHaveBean(com.ciplnew.bugtracking.graphql.BugTrackInstrumentation::class.java)
        assertThat(it).hasSingleBean(com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation::class.java)
      }
  }

  @Test
  fun `does not monitor @Scheduled methods by default`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it).doesNotHaveBean("bugtrackingScheduledCheckInAdvisor")
    }
  }

  @Test
  fun `monitors @Scheduled methods when monitor-scheduled-tasks is enabled`() {
    baseContextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.monitor-scheduled-tasks=true",
        "bugtracking.exclude-scheduled-tasks[0]=BugTrackAutoConfigurationTest.ScheduledJobs.excluded",
      )
      .withConfiguration(AutoConfigurations.of(AopAutoConfiguration::class.java))
      .withUserConfiguration(
        MockTransportConfiguration::class.java,
        ScheduledJobsConfiguration::class.java,
      )
      .run {
        assertThat(it).hasBean("bugtrackingScheduledCheckInAdvisor")
        val transport = it.getBean(ITransport::class.java)
        val captor = argumentCaptor<BugTrackEnvelope>()
        verify(transport, timeout(5000).times(2)).send(any(), anyOrNull())
        verify(transport, after(500).times(2)).send(captor.capture(), anyOrNull())
        val payloads =
          captor.allValues.map { envelope -> String(envelope.items.first().data, Charsets.UTF_8) }
        assertThat(payloads).allMatch { payload ->
          payload.contains(
            "\"monitor_slug\":\"bugtracking-auto-configuration-test-scheduled-jobs-sync\"",
          )
        }
        assertThat(payloads[0]).contains("\"value\":1,\"unit\":\"hour\"")
        assertThat(payloads[1]).contains("\"status\":\"ok\"")
      }
  }

  @Test
  fun `BugTrack quartz job listener is added`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.enable-automatic-checkins=true",
      )
      .withUserConfiguration(QuartzAutoConfiguration::class.java)
      .run {
        val jobListeners = it.getBean(Scheduler::class.java).listenerManager.jobListeners
        assertThat(jobListeners).hasSize(1)
        assertThat(jobListeners[0])
          .matches({ it.name == "bugtracking-job-listener" }, "is bugtracking job listener")
      }
  }

  @Test
  fun `user defined SchedulerFactoryBeanCustomizer overrides BugTrack Customizer`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.enable-automatic-checkins=true",
      )
      .withUserConfiguration(
        QuartzAutoConfiguration::class.java,
        CustomSchedulerFactoryBeanCustomizerConfiguration::class.java,
      )
      .run {
        val jobListeners = it.getBean(Scheduler::class.java).listenerManager.jobListeners
        assertThat(jobListeners).hasSize(1)
        assertThat(jobListeners[0])
          .matches({ it.name == "custom-job-listener" }, "is custom job listener")
      }
  }

  @Test
  fun `registers SpringProfilesEventProcessor on BugTrackOptions`() {
    contextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run {
      assertThat(it.getBean(BugTrackOptions::class.java).eventProcessors).anyMatch { processor ->
        processor.javaClass == SpringProfilesEventProcessor::class.java
      }
    }
  }

  @Test
  fun `when AgentMarker is on the classpath and ContinuousProfiling is enabled IContinuousProfiler and IProfileConverter beans are created and set on options`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.profile-session-sample-rate=1.0",
      )
      .run {
        assertThat(it).hasSingleBean(IContinuousProfiler::class.java)
        assertThat(it).hasSingleBean(IProfileConverter::class.java)
        assertThat(it)
          .getBean(IProfileConverter::class.java)
          .isInstanceOf(
            AsyncProfilerProfileConverterProvider.AsyncProfilerProfileConverter::class.java,
          )
        assertThat(it)
          .getBean(IContinuousProfiler::class.java)
          .isInstanceOf(JavaContinuousProfiler::class.java)
        assertThat(it)
          .getBean(IProfileConverter::class.java)
          .isSameAs(BugTrack.getGlobalScope().options.profilerConverter)
        assertThat(it)
          .getBean(IContinuousProfiler::class.java)
          .isSameAs(BugTrack.getGlobalScope().options.continuousProfiler)
      }
  }

  @Test
  fun `when AgentMarker is on the classpath and ContinuousProfiling is enabled IContinuousProfiler and IProfileConverter exist beans are taken from options`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()

    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.profile-session-sample-rate=1.0",
        "bugtracking.auto-init=false",
        "debug=true",
      )
      .withUserConfiguration(CustomProfilerOptionsConfigurationConfiguration::class.java)
      .run {
        val profiler = it.getBean(IContinuousProfiler::class.java)
        assertTrue(isMock(profiler))
        assertThat(it).hasSingleBean(IContinuousProfiler::class.java)
        assertThat(it).hasSingleBean(IProfileConverter::class.java)
        assertThat(it)
          .getBean(IProfileConverter::class.java)
          .isSameAs(BugTrack.getGlobalScope().options.profilerConverter)
        assertThat(it)
          .getBean(IContinuousProfiler::class.java)
          .isSameAs(BugTrack.getGlobalScope().options.continuousProfiler)
      }
  }

  @Test
  fun `when AgentMarker is on the classpath and ContinuousProfiling is disabled NoOp Beans are created`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()

    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", "bugtracking.auto-init=false")
      .run {
        assertThat(it).hasSingleBean(IContinuousProfiler::class.java)
        assertThat(it).hasSingleBean(IProfileConverter::class.java)
        assertThat(it)
          .getBean(IProfileConverter::class.java)
          .isInstanceOf(NoOpProfileConverter::class.java)
        assertThat(it)
          .getBean(IContinuousProfiler::class.java)
          .isInstanceOf(NoOpContinuousProfiler::class.java)
      }
  }

  @Test
  fun `when AgentMarker is not on the classpath and ContinuousProfiling is enabled IContinuousProfiler and IProfileConverter beans are not created`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.profile-session-sample-rate=1.0",
        "debug=true",
      )
      .withClassLoader(FilteredClassLoader(AgentMarker::class.java, OpenTelemetry::class.java))
      .run {
        assertThat(it).doesNotHaveBean(IContinuousProfiler::class.java)
        assertThat(it).doesNotHaveBean(IProfileConverter::class.java)
      }
  }

  @Test
  fun `when JavaContinuousProfiler is not on the classpath and ContinuousProfiling is enabled IProfileConverter beans are not created`() {
    BugTrackIntegrationPackageStorage.getInstance().clearStorage()
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.profile-session-sample-rate=1.0",
        "debug=true",
      )
      .withClassLoader(FilteredClassLoader(JavaContinuousProfiler::class.java))
      .run {
        assertThat(it).doesNotHaveBean(IContinuousProfiler::class.java)
        assertThat(it).doesNotHaveBean(IProfileConverter::class.java)
      }
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomSchedulerFactoryBeanCustomizerConfiguration {
    class MyJobListener : JobListener {
      override fun getName() = "custom-job-listener"

      override fun jobToBeExecuted(context: JobExecutionContext?) {
        // do nothing
      }

      override fun jobExecutionVetoed(context: JobExecutionContext?) {
        // do nothing
      }

      override fun jobWasExecuted(
        context: JobExecutionContext?,
        jobException: JobExecutionException?,
      ) {
        // do nothing
      }
    }

    @Bean
    open fun mySchedulerFactoryBeanCustomizer(): SchedulerFactoryBeanCustomizer {
      return SchedulerFactoryBeanCustomizer { schedulerFactoryBean ->
        schedulerFactoryBean.setGlobalJobListeners(MyJobListener())
      }
    }
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomOptionsConfigurationConfiguration {

    @Bean
    open fun customOptionsConfiguration() =
      BugTrack.OptionsConfiguration<BugTrackOptions> { it.setBeforeSend(null) }

    @Bean open fun beforeSendCallback() = CustomBeforeSendCallback()
  }

  @Configuration(proxyBeanMethods = false)
  open class OverridingOptionsConfigurationConfiguration {

    @Bean open fun bugtrackingOptionsConfiguration() = BugTrack.OptionsConfiguration<BugTrackOptions> {}
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomProfilerOptionsConfigurationConfiguration {
    private val profiler = mock<IContinuousProfiler>()

    @Bean
    open fun customOptionsConfiguration() =
      BugTrack.OptionsConfiguration<BugTrackOptions> { it.setContinuousProfiler(profiler) }

    @Bean open fun beforeSendCallback() = CustomBeforeSendCallback()
  }

  @Configuration(proxyBeanMethods = false)
  open class MockTransportConfiguration {

    private val transport = mock<ITransport>()

    @Bean
    open fun mockTransportFactory(): ITransportFactory {
      val factory = mock<ITransportFactory>()
      whenever(factory.create(any(), any())).thenReturn(transport)
      return factory
    }

    @Bean open fun bugtrackingTransport() = transport
  }

  @Configuration(proxyBeanMethods = false)
  @EnableScheduling
  open class ScheduledJobsConfiguration {
    @Bean open fun scheduledJobs() = ScheduledJobs()
  }

  open class ScheduledJobs {
    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS) open fun sync() {}

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.HOURS) open fun excluded() {}
  }

  @Configuration(proxyBeanMethods = false)
  open class NoOpTransportConfiguration {

    @Bean
    open fun noOpTransportFactory(): ITransportFactory {
      return NoOpTransportFactory.getInstance()
    }
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomBeforeSendCallbackConfiguration {

    @Bean open fun beforeSendCallback() = CustomBeforeSendCallback()
  }

  class CustomBeforeSendCallback : BugTrackOptions.BeforeSendCallback {
    override fun execute(event: BugTrackEvent, hint: Hint): BugTrackEvent? = null
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomBeforeSendLogsCallbackConfiguration {

    @Bean open fun beforeSendCallback() = CustomBeforeSendLogsCallback()
  }

  class CustomBeforeSendLogsCallback : BugTrackOptions.Logs.BeforeSendLogCallback {
    override fun execute(event: BugTrackLogEvent): BugTrackLogEvent? = null
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomBeforeSendMetricCallbackConfiguration {

    @Bean open fun beforeSendCallback() = CustomBeforeSendMetricCallback()
  }

  class CustomBeforeSendMetricCallback : BugTrackOptions.Metrics.BeforeSendMetricCallback {
    override fun execute(metric: BugTrackMetricsEvent, hint: Hint): BugTrackMetricsEvent? = null
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomBeforeSendTransactionCallbackConfiguration {

    @Bean open fun beforeSendTransactionCallback() = CustomBeforeSendTransactionCallback()
  }

  class CustomBeforeSendTransactionCallback : BugTrackOptions.BeforeSendTransactionCallback {
    override fun execute(event: BugTrackTransaction, hint: Hint): BugTrackTransaction? = null
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomBeforeBreadcrumbCallbackConfiguration {

    @Bean open fun beforeBreadcrumbCallback() = CustomBeforeBreadcrumbCallback()
  }

  class CustomBeforeBreadcrumbCallback : BugTrackOptions.BeforeBreadcrumbCallback {
    override fun execute(breadcrumb: Breadcrumb, hint: Hint): Breadcrumb? = null
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomOnDiscardCallbackConfiguration {

    @Bean open fun onDiscardCallback() = CustomOnDiscardCallback()
  }

  class CustomOnDiscardCallback : BugTrackOptions.OnDiscardCallback {
    override fun execute(reason: DiscardReason, category: DataCategory, countToAdd: Long) {}
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomEventProcessorConfiguration {

    @Bean open fun customEventProcessor() = CustomEventProcessor()
  }

  class CustomEventProcessor : EventProcessor {
    override fun process(event: BugTrackEvent, hint: Hint) = null
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomIntegrationConfiguration {

    @Bean open fun customIntegration() = CustomIntegration()
  }

  class CustomIntegration : Integration {
    override fun register(scopes: IScopes, options: BugTrackOptions) {}
  }

  @Configuration(proxyBeanMethods = false)
  open class CustomTransportGateConfiguration {

    @Bean open fun customTransportGate() = CustomTransportGate()
  }

  class CustomTransportGate : ITransportGate {
    override fun isConnected() = true
  }

  @Configuration(proxyBeanMethods = false)
  open class MockGitPropertiesConfiguration {

    @Bean
    open fun gitProperties(): GitProperties {
      val git = mock<GitProperties>()
      whenever(git.commitId).thenReturn("git-commit-id")
      return git
    }
  }

  @Configuration
  open class BugTrackUserProviderConfiguration {

    @Bean open fun userProvider() = CustomBugTrackUserProvider()
  }

  @Configuration
  open class BugTrackHighestOrderUserProviderConfiguration {

    @Bean @Order(Ordered.HIGHEST_PRECEDENCE) open fun userProvider() = CustomBugTrackUserProvider()
  }

  @Configuration
  open class CustomBugTrackTracingFilter {

    @Bean open fun bugtrackingTracingFilter() = mock<Filter>()
  }

  @Configuration
  open class CustomBugTrackPerformancePointcutConfiguration {

    @Bean open fun bugtrackingTransactionPointcut() = NameMatchMethodPointcut()

    @Bean open fun bugtrackingSpanPointcut() = NameMatchMethodPointcut()
  }

  @Configuration
  open class CustomTracesSamplerCallbackConfiguration {

    @Bean open fun tracingSamplerCallback() = CustomTracesSamplerCallback()
  }

  /** this should be taken care of by the otel spring starter in a real application */
  @Configuration
  open class OtelBeanConfig {

    @Bean open fun openTelemetry() = OpenTelemetry.noop()
  }

  class CustomTracesSamplerCallback : BugTrackOptions.TracesSamplerCallback {
    override fun sample(samplingContext: SamplingContext) = 1.0
  }

  open class CustomBugTrackUserProvider : BugTrackUserProvider {
    override fun provideUser(): User? {
      val user = User()
      user.username = "john.smith"
      return user
    }
  }

  private fun <C : ApplicationContext> ApplicationContextAssert<C>.hasBugTrackTransactionBeans():
    ApplicationContextAssert<C> {
    this.hasBean("bugtrackingTransactionPointcut")
    this.hasBean("bugtrackingTransactionAdvice")
    this.hasBean("bugtrackingTransactionAdvisor")
    return this
  }

  private fun <C : ApplicationContext> ApplicationContextAssert<C>
    .doesNotHaveBugTrackTransactionBeans(): ApplicationContextAssert<C> {
    this.doesNotHaveBean("bugtrackingTransactionPointcut")
    this.doesNotHaveBean("bugtrackingTransactionAdvice")
    this.doesNotHaveBean("bugtrackingTransactionAdvisor")
    return this
  }

  private fun <C : ApplicationContext> ApplicationContextAssert<C>.hasBugTrackSpanBeans():
    ApplicationContextAssert<C> {
    this.hasBean("bugtrackingSpanPointcut")
    this.hasBean("bugtrackingSpanAdvice")
    this.hasBean("bugtrackingSpanAdvisor")
    return this
  }

  private fun <C : ApplicationContext> ApplicationContextAssert<C>.doesNotHaveBugTrackSpanBeans():
    ApplicationContextAssert<C> {
    this.doesNotHaveBean("bugtrackingSpanPointcut")
    this.doesNotHaveBean("bugtrackingSpanAdvice")
    this.doesNotHaveBean("bugtrackingSpanAdvisor")
    return this
  }

  private fun <C : ApplicationContext> ApplicationContextAssert<C>
    .hasBugTrackExceptionParameterAdviceBeans(): ApplicationContextAssert<C> {
    this.hasBean("bugtrackingCaptureExceptionParameterPointcut")
    this.hasBean("bugtrackingCaptureExceptionParameterAdvice")
    this.hasBean("bugtrackingCaptureExceptionParameterAdvisor")
    return this
  }

  private fun <C : ApplicationContext> ApplicationContextAssert<C>
    .doesNotHaveBugTrackExceptionParameterAdviceBeans(): ApplicationContextAssert<C> {
    this.doesNotHaveBean("bugtrackingCaptureExceptionParameterPointcut")
    this.doesNotHaveBean("bugtrackingCaptureExceptionParameterAdvice")
    this.doesNotHaveBean("bugtrackingCaptureExceptionParameterAdvisor")
    return this
  }

  private fun ApplicationContext.getBugTrackUserProviders(): List<BugTrackUserProvider> {
    val userFilter =
      this.getBean("bugtrackingUserFilter", FilterRegistrationBean::class.java).filter
        as BugTrackUserFilter
    return userFilter.bugtrackingUserProviders
  }
}
