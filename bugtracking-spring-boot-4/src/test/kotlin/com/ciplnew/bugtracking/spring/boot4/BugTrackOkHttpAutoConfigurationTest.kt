package com.ciplnew.bugtracking.spring.boot4

import com.google.common.truth.Truth.assertThat
import io.opentelemetry.api.OpenTelemetry
import com.ciplnew.bugtracking.ITransportFactory
import com.ciplnew.bugtracking.NoOpTransportFactory
import com.ciplnew.bugtracking.okhttp.BugTrackOkHttpEventListener
import com.ciplnew.bugtracking.okhttp.BugTrackOkHttpInterceptor
import com.ciplnew.bugtracking.opentelemetry.BugTrackAutoConfigurationCustomizerProvider
import com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.test.context.FilteredClassLoader
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

class BugTrackOkHttpAutoConfigurationTest {

  private val baseContextRunner =
    ApplicationContextRunner()
      .withUserConfiguration(TestApplication::class.java, NoOpTransportConfiguration::class.java)
      .withPropertyValues(
        "bugtracking.shutdownTimeoutMillis=0",
        "bugtracking.sessionFlushTimeoutMillis=0",
        "bugtracking.flushTimeoutMillis=0",
        "bugtracking.send-modules=false",
        "bugtracking.enable-backpressure-handling=false",
        "bugtracking.enable-spotlight=false",
      )

  private val contextRunner =
    baseContextRunner.withPropertyValues("bugtracking.clients.ok-http-enabled=true")

  private val noOtelClassLoader =
    FilteredClassLoader(
      BugTrackAutoConfigurationCustomizerProvider::class.java,
      AgentMarker::class.java,
    )

  private val noOtelContextRunner = contextRunner.withClassLoader(noOtelClassLoader)

  @Test
  fun `does not modify clients unless explicitly enabled`() {
    for (properties in
      listOf(emptyArray<String>(), arrayOf("bugtracking.clients.ok-http-enabled=false"))) {
      val plainClient = OkHttpClient()
      val manualClient =
        OkHttpClient.Builder()
          .addInterceptor(BugTrackOkHttpInterceptor())
          .eventListener(BugTrackOkHttpEventListener())
          .build()

      baseContextRunner
        .withClassLoader(noOtelClassLoader)
        .withPropertyValues("bugtracking.dsn=http://key@localhost/proj", *properties)
        .withBean("plainClient", OkHttpClient::class.java, { plainClient })
        .withBean("manualClient", OkHttpClient::class.java, { manualClient })
        .run { context ->
          assertThat(context.getBean("plainClient")).isSameInstanceAs(plainClient)
          assertThat(context.getBean("manualClient")).isSameInstanceAs(manualClient)
          assertThat(context.getBeansOfType(BugTrackOkHttpClientBeanPostProcessor::class.java))
            .isEmpty()
          assertThat(context.getBean(BugTrackProperties::class.java).clients.isOkHttpEnabled)
            .isFalse()
        }
    }
  }

  @Test
  fun `instruments a Spring managed OkHttpClient`() {
    noOtelContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(OkHttpClientConfiguration::class.java)
      .run { context ->
        val client = context.getBean(OkHttpClient::class.java)
        val existingInterceptor = context.getBean("existingInterceptor", Interceptor::class.java)

        assertThat(context.getBean(BugTrackProperties::class.java).clients.isOkHttpEnabled).isTrue()
        assertThat(client.connectTimeoutMillis).isEqualTo(1234)
        assertThat(client.interceptors).contains(existingInterceptor)
        assertThat(client.interceptors.filterIsInstance<BugTrackOkHttpInterceptor>()).hasSize(1)
        assertThat(client.interceptors.last()).isInstanceOf(BugTrackOkHttpInterceptor::class.java)

        val call = mock<Call>()
        whenever(call.request()).thenReturn(Request.Builder().url("https://example.com").build())
        val listener = client.eventListenerFactory.create(call)
        assertThat(listener).isInstanceOf(BugTrackOkHttpEventListener::class.java)

        listener.callStart(call)
        assertThat(context.getBean(RecordingEventListener::class.java).callStarted.get()).isTrue()
        listener.callEnd(call)
      }
  }

  @Test
  fun `instruments every Spring managed OkHttpClient`() {
    noOtelContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(MultipleOkHttpClientsConfiguration::class.java)
      .run { context ->
        val clients = context.getBeansOfType(OkHttpClient::class.java)

        assertThat(clients).hasSize(2)
        clients.values.forEach { client ->
          assertThat(client.interceptors.filterIsInstance<BugTrackOkHttpInterceptor>()).hasSize(1)
          assertThat(client.interceptors.last()).isInstanceOf(BugTrackOkHttpInterceptor::class.java)
        }
      }
  }

  @Test
  fun `forwards canceled before callStart to the original event listener`() {
    noOtelContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(OkHttpClientConfiguration::class.java)
      .run { context ->
        val client = context.getBean(OkHttpClient::class.java)

        // OkHttp creates the listener in the Call constructor and reports canceled() even if
        // the call is never executed, i.e. before callStart() ever happens
        client.newCall(Request.Builder().url("https://example.com").build()).cancel()

        assertThat(context.getBean(RecordingEventListener::class.java).callCanceled.get()).isTrue()
      }
  }

  @Test
  fun `does not wrap a BugTrack listener created by the original factory`() {
    val bugtrackingListener = BugTrackOkHttpEventListener()
    val client = OkHttpClient.Builder().eventListenerFactory { bugtrackingListener }.build()

    noOtelContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withBean("okHttpClient", OkHttpClient::class.java, { client })
      .run { context ->
        val instrumented = context.getBean(OkHttpClient::class.java)

        assertThat(instrumented.eventListenerFactory.create(mock()))
          .isSameInstanceAs(bugtrackingListener)
        assertThat(instrumented.interceptors.filterIsInstance<BugTrackOkHttpInterceptor>()).hasSize(1)
      }
  }

  @Test
  fun `does not duplicate an existing BugTrack interceptor`() {
    noOtelContextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(ManuallyInstrumentedOkHttpClientConfiguration::class.java)
      .run { context ->
        val client = context.getBean(OkHttpClient::class.java)

        assertThat(client.interceptors.filterIsInstance<BugTrackOkHttpInterceptor>()).hasSize(1)
        assertThat(client.eventListenerFactory.create(mock()))
          .isInstanceOf(BugTrackOkHttpEventListener::class.java)
      }
  }

  @Test
  fun `post processor is idempotent`() {
    val processor = BugTrackOkHttpClientBeanPostProcessor()
    val firstResult =
      processor.postProcessAfterInitialization(OkHttpClient(), "okHttpClient") as OkHttpClient
    val secondResult =
      processor.postProcessAfterInitialization(firstResult, "okHttpClient") as OkHttpClient

    assertThat(secondResult).isSameInstanceAs(firstResult)
    assertThat(secondResult.interceptors.filterIsInstance<BugTrackOkHttpInterceptor>()).hasSize(1)
  }

  @Test
  fun `does not replace unrelated beans`() {
    val processor = BugTrackOkHttpClientBeanPostProcessor()
    val bean = Any()

    assertThat(processor.postProcessAfterInitialization(bean, "bean")).isSameInstanceAs(bean)
  }

  @Test
  fun `does not replace OkHttpClient subclasses`() {
    val processor = BugTrackOkHttpClientBeanPostProcessor()
    val client = CustomOkHttpClient()

    assertThat(processor.postProcessAfterInitialization(client, "okHttpClient"))
      .isSameInstanceAs(client)
    assertThat(client.interceptors).isEmpty()
  }

  @Test
  fun `does not instrument when OpenTelemetry agent is present`() {
    contextRunner
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(OkHttpClientConfiguration::class.java)
      .run { context ->
        val client = context.getBean(OkHttpClient::class.java)

        assertThat(client.interceptors.filterIsInstance<BugTrackOkHttpInterceptor>()).isEmpty()
        assertThat(client.eventListenerFactory.create(mock()))
          .isNotInstanceOf(BugTrackOkHttpEventListener::class.java)
      }
  }

  @Test
  fun `instruments when BugTrack OpenTelemetry integration is used without the agent`() {
    contextRunner
      .withClassLoader(FilteredClassLoader(AgentMarker::class.java))
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(
        OkHttpClientConfiguration::class.java,
        OpenTelemetryConfiguration::class.java,
      )
      .run { context ->
        val client = context.getBean(OkHttpClient::class.java)

        assertThat(client.interceptors.filterIsInstance<BugTrackOkHttpInterceptor>()).hasSize(1)
        assertThat(client.eventListenerFactory.create(mock()))
          .isInstanceOf(BugTrackOkHttpEventListener::class.java)
      }
  }

  @Test
  fun `does not instrument OkHttpClient without a dsn`() {
    noOtelContextRunner.withUserConfiguration(OkHttpClientConfiguration::class.java).run { context
      ->
      val client = context.getBean(OkHttpClient::class.java)

      assertThat(client.interceptors.filterIsInstance<BugTrackOkHttpInterceptor>()).isEmpty()
      assertThat(client.eventListenerFactory.create(mock()))
        .isNotInstanceOf(BugTrackOkHttpEventListener::class.java)
    }
  }

  @Test
  fun `does not create a default OkHttpClient`() {
    noOtelContextRunner.withPropertyValues("bugtracking.dsn=http://key@localhost/proj").run { context ->
      assertThat(context.getBeansOfType(OkHttpClient::class.java)).isEmpty()
    }
  }

  @Test
  fun `does not instrument when bugtracking-okhttp is not on the classpath`() {
    contextRunner
      .withClassLoader(
        FilteredClassLoader(
          BugTrackOkHttpInterceptor::class.java,
          BugTrackAutoConfigurationCustomizerProvider::class.java,
          AgentMarker::class.java,
        ),
      )
      .withPropertyValues("bugtracking.dsn=http://key@localhost/proj")
      .withUserConfiguration(OkHttpClientConfiguration::class.java)
      .run { context ->
        val client = context.getBean(OkHttpClient::class.java)
        assertThat(client.interceptors).hasSize(1)
        assertThat(client.interceptors.first().javaClass.name)
          .isEqualTo(OkHttpClientConfiguration.ExistingInterceptor::class.java.name)
      }
  }

  @Configuration(proxyBeanMethods = false) @EnableAutoConfiguration open class TestApplication

  @Configuration(proxyBeanMethods = false)
  open class OpenTelemetryConfiguration {
    @Bean open fun openTelemetry(): OpenTelemetry = OpenTelemetry.noop()
  }

  @Configuration(proxyBeanMethods = false)
  open class NoOpTransportConfiguration {
    @Bean open fun noOpTransportFactory(): ITransportFactory = NoOpTransportFactory.getInstance()
  }

  @Configuration(proxyBeanMethods = false)
  open class OkHttpClientConfiguration {
    @Bean open fun existingInterceptor(): Interceptor = ExistingInterceptor()

    @Bean open fun recordingEventListener(): RecordingEventListener = RecordingEventListener()

    @Bean
    open fun okHttpClient(
      existingInterceptor: Interceptor,
      recordingEventListener: RecordingEventListener,
    ): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(1234, TimeUnit.MILLISECONDS)
        .addInterceptor(existingInterceptor)
        .eventListener(recordingEventListener)
        .build()

    class ExistingInterceptor : Interceptor {
      override fun intercept(chain: Interceptor.Chain) = chain.proceed(chain.request())
    }
  }

  @Configuration(proxyBeanMethods = false)
  open class MultipleOkHttpClientsConfiguration {
    @Bean open fun firstOkHttpClient(): OkHttpClient = OkHttpClient()

    @Bean open fun secondOkHttpClient(): OkHttpClient = OkHttpClient()
  }

  @Configuration(proxyBeanMethods = false)
  open class ManuallyInstrumentedOkHttpClientConfiguration {
    @Bean
    open fun okHttpClient(): OkHttpClient =
      OkHttpClient.Builder().addInterceptor(BugTrackOkHttpInterceptor()).build()
  }

  class CustomOkHttpClient : OkHttpClient()

  class RecordingEventListener : EventListener() {
    val callStarted = AtomicBoolean(false)
    val callCanceled = AtomicBoolean(false)

    override fun callStart(call: Call) {
      callStarted.set(true)
    }

    override fun canceled(call: Call) {
      callCanceled.set(true)
    }
  }
}
