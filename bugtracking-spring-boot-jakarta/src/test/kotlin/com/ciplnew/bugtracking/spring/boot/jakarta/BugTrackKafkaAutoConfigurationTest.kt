package com.ciplnew.bugtracking.spring.boot.jakarta

import com.ciplnew.bugtracking.kafka.BugTrackKafkaProducer
import com.ciplnew.bugtracking.opentelemetry.BugTrackAutoConfigurationCustomizerProvider
import com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker
import com.ciplnew.bugtracking.spring.jakarta.kafka.BugTrackKafkaConsumerBeanPostProcessor
import com.ciplnew.bugtracking.spring.jakarta.kafka.BugTrackKafkaProducerBeanPostProcessor
import kotlin.test.Test
import org.assertj.core.api.Assertions.assertThat
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.FilteredClassLoader
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.kafka.core.KafkaTemplate

class BugTrackKafkaAutoConfigurationTest {

  private val contextRunner =
    ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(BugTrackAutoConfiguration::class.java))
      .withPropertyValues(
        "bugtracking.dsn=http://key@localhost/proj",
        "bugtracking.traces-sample-rate=1.0",
        "bugtracking.shutdownTimeoutMillis=0",
        "bugtracking.sessionFlushTimeoutMillis=0",
        "bugtracking.flushTimeoutMillis=0",
        "bugtracking.readTimeoutMillis=50",
        "bugtracking.connectionTimeoutMillis=50",
        "bugtracking.send-modules=false",
        "bugtracking.debug=false",
      )

  private val noOtelClassLoader =
    FilteredClassLoader(
      BugTrackAutoConfigurationCustomizerProvider::class.java,
      AgentMarker::class.java,
    )

  private val noOtelCustomizerClassLoader =
    FilteredClassLoader(BugTrackAutoConfigurationCustomizerProvider::class.java)

  private val noBugTrackKafkaClassLoader =
    FilteredClassLoader(
      BugTrackKafkaProducer::class.java,
      BugTrackAutoConfigurationCustomizerProvider::class.java,
      AgentMarker::class.java,
    )

  private val noSpringKafkaClassLoader =
    FilteredClassLoader(
      KafkaTemplate::class.java,
      BugTrackAutoConfigurationCustomizerProvider::class.java,
      AgentMarker::class.java,
    )

  @Test
  fun `registers Kafka BPPs when queue tracing is enabled`() {
    contextRunner
      .withClassLoader(noOtelClassLoader)
      .withPropertyValues("bugtracking.enable-queue-tracing=true")
      .run { context ->
        assertThat(context).hasSingleBean(BugTrackKafkaProducerBeanPostProcessor::class.java)
        assertThat(context).hasSingleBean(BugTrackKafkaConsumerBeanPostProcessor::class.java)
      }
  }

  @Test
  fun `does not register Kafka BPPs when queue tracing is disabled`() {
    contextRunner.withClassLoader(noOtelClassLoader).run { context ->
      assertThat(context).doesNotHaveBean(BugTrackKafkaProducerBeanPostProcessor::class.java)
      assertThat(context).doesNotHaveBean(BugTrackKafkaConsumerBeanPostProcessor::class.java)
    }
  }

  @Test
  fun `does not register Kafka BPPs when bugtracking-kafka is not present`() {
    contextRunner
      .withClassLoader(noBugTrackKafkaClassLoader)
      .withPropertyValues("bugtracking.enable-queue-tracing=true")
      .run { context ->
        assertThat(context).doesNotHaveBean(BugTrackKafkaProducerBeanPostProcessor::class.java)
        assertThat(context).doesNotHaveBean(BugTrackKafkaConsumerBeanPostProcessor::class.java)
      }
  }

  @Test
  fun `does not register Kafka BPPs when spring-kafka is not present`() {
    contextRunner
      .withClassLoader(noSpringKafkaClassLoader)
      .withPropertyValues("bugtracking.enable-queue-tracing=true")
      .run { context ->
        assertThat(context).doesNotHaveBean(BugTrackKafkaProducerBeanPostProcessor::class.java)
        assertThat(context).doesNotHaveBean(BugTrackKafkaConsumerBeanPostProcessor::class.java)
      }
  }

  @Test
  fun `does not register Kafka BPPs when queue tracing is explicitly false`() {
    contextRunner
      .withClassLoader(noOtelClassLoader)
      .withPropertyValues("bugtracking.enable-queue-tracing=false")
      .run { context ->
        assertThat(context).doesNotHaveBean(BugTrackKafkaProducerBeanPostProcessor::class.java)
        assertThat(context).doesNotHaveBean(BugTrackKafkaConsumerBeanPostProcessor::class.java)
      }
  }

  @Test
  fun `does not register Kafka BPPs when OpenTelemetry agent is present`() {
    contextRunner
      .withClassLoader(noOtelCustomizerClassLoader)
      .withPropertyValues("bugtracking.enable-queue-tracing=true")
      .run { context ->
        assertThat(context).doesNotHaveBean(BugTrackKafkaProducerBeanPostProcessor::class.java)
        assertThat(context).doesNotHaveBean(BugTrackKafkaConsumerBeanPostProcessor::class.java)
      }
  }

  @Test
  fun `does not register Kafka BPPs when OpenTelemetry integration is present`() {
    contextRunner.withPropertyValues("bugtracking.enable-queue-tracing=true").run { context ->
      assertThat(context).doesNotHaveBean(BugTrackKafkaProducerBeanPostProcessor::class.java)
      assertThat(context).doesNotHaveBean(BugTrackKafkaConsumerBeanPostProcessor::class.java)
    }
  }
}
