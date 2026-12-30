package com.ciplnew.bugtracking.spring.boot.jakarta

import io.micrometer.context.ThreadLocalAccessor
import com.ciplnew.bugtracking.ITransportFactory
import com.ciplnew.bugtracking.NoOpTransportFactory
import com.ciplnew.bugtracking.spring.jakarta.webflux.BugTrackWebExceptionHandler
import com.ciplnew.bugtracking.spring.jakarta.webflux.BugTrackWebFilter
import com.ciplnew.bugtracking.spring.jakarta.webflux.BugTrackWebFilterWithThreadLocalAccessor
import kotlin.test.Test
import org.assertj.core.api.Assertions.assertThat
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.autoconfigure.web.reactive.WebFluxAutoConfiguration
import org.springframework.boot.test.context.FilteredClassLoader
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import reactor.core.scheduler.Schedulers

class BugTrackWebfluxAutoConfigurationTest {
  // Base context runner with performance optimizations
  private val baseContextRunner =
    ReactiveWebApplicationContextRunner()
      .withConfiguration(
        AutoConfigurations.of(
          WebFluxAutoConfiguration::class.java,
          BugTrackWebfluxAutoConfiguration::class.java,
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

  @Test
  fun `configures bugtrackingWebFilter`() {
    dsnEnabledRunner.run {
      assertThat(it).hasSingleBean(BugTrackWebFilterWithThreadLocalAccessor::class.java)
      assertThat(it).doesNotHaveBean(BugTrackWebFilter::class.java)
    }
  }

  @Test
  fun `configures exception handler`() {
    dsnEnabledRunner.run { assertThat(it).hasSingleBean(BugTrackWebExceptionHandler::class.java) }
  }

  @Test
  fun `does not run when reactor is not on the classpath`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withClassLoader(FilteredClassLoader(Schedulers::class.java))
      .run {
        assertThat(it).doesNotHaveBean(BugTrackWebExceptionHandler::class.java)
        assertThat(it).doesNotHaveBean(BugTrackWebFilter::class.java)
      }
  }

  @Test
  fun `does not run when dsn is not configured`() {
    contextRunner.withClassLoader(FilteredClassLoader(Schedulers::class.java)).run {
      assertThat(it).doesNotHaveBean(BugTrackWebExceptionHandler::class.java)
      assertThat(it).doesNotHaveBean(BugTrackWebFilter::class.java)
    }
  }

  @Test
  fun `configures web filter with ThreadLocalAccessor support if available and enabled`() {
    dsnEnabledRunner.withPropertyValues("bugtracking.reactive.thread-local-accessor-enabled=true").run {
      assertThat(it).hasSingleBean(BugTrackWebFilterWithThreadLocalAccessor::class.java)
      assertThat(it).doesNotHaveBean(BugTrackWebFilter::class.java)
    }
  }

  @Test
  fun `does not configure web filter with ThreadLocalAccessor support if disabled`() {
    dsnEnabledRunner.withPropertyValues("bugtracking.reactive.thread-local-accessor-enabled=false").run {
      assertThat(it).doesNotHaveBean(BugTrackWebFilterWithThreadLocalAccessor::class.java)
      assertThat(it).hasSingleBean(BugTrackWebFilter::class.java)
    }
  }

  @Test
  fun `does not configure web filter with ThreadLocalAccessor support if not available`() {
    contextRunner
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.reactive.thread-local-accessor-enabled=true",
      )
      .withClassLoader(FilteredClassLoader(ThreadLocalAccessor::class.java))
      .run { assertThat(it).doesNotHaveBean(BugTrackWebFilterWithThreadLocalAccessor::class.java) }
  }

  @Configuration(proxyBeanMethods = false)
  open class NoOpTransportConfiguration {

    @Bean
    open fun noOpTransportFactory(): ITransportFactory {
      return NoOpTransportFactory.getInstance()
    }
  }
}
