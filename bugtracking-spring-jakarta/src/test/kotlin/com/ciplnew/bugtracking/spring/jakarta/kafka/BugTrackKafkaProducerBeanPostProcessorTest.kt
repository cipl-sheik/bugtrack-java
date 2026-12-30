package com.ciplnew.bugtracking.spring.jakarta.kafka

import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.test.initForTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.apache.kafka.clients.producer.Producer
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.kafka.core.DefaultKafkaProducerFactory
import org.springframework.kafka.core.ProducerFactory
import org.springframework.kafka.core.ProducerPostProcessor

class BugTrackKafkaProducerBeanPostProcessorTest {

  @BeforeTest
  fun setup() {
    initForTest { it.dsn = "https://key@bugtracking.io/proj" }
  }

  @AfterTest
  fun teardown() {
    BugTrack.close()
  }

  @Test
  fun `registers BugTrack post-processor on ProducerFactory`() {
    val factory = mock<ProducerFactory<String, String>>()
    val pp = BugTrackKafkaProducerBeanPostProcessor.BugTrackProducerPostProcessor<String, String>()
    whenever(factory.postProcessors).thenReturn(listOf(pp))
    val processor = BugTrackKafkaProducerBeanPostProcessor()

    processor.postProcessAfterInitialization(factory, "kafkaProducerFactory")

    val captor = argumentCaptor<ProducerPostProcessor<String, String>>()
    verify(factory).addPostProcessor(captor.capture())
    assertTrue(
      captor.firstValue is BugTrackKafkaProducerBeanPostProcessor.BugTrackProducerPostProcessor<*, *>,
    )
  }

  @Test
  fun `does not throw when addPostProcessor is a no-op (default interface method)`() {
    // Factory using the default no-op addPostProcessor / getPostProcessors
    val factory = mock<ProducerFactory<String, String>>()
    whenever(factory.postProcessors).thenReturn(emptyList())
    val processor = BugTrackKafkaProducerBeanPostProcessor()

    // Should complete without throwing, and log a warning via ScopesAdapter
    processor.postProcessAfterInitialization(factory, "myFactory")

    verify(factory).addPostProcessor(any())
  }

  @Test
  fun `does not modify non-ProducerFactory beans`() {
    val someBean = "not a producer factory"
    val processor = BugTrackKafkaProducerBeanPostProcessor()

    val result = processor.postProcessAfterInitialization(someBean, "someBean")

    assertSame(someBean, result)
  }

  @Test
  fun `returns the same bean instance`() {
    val factory = mock<ProducerFactory<String, String>>()
    val pp = BugTrackKafkaProducerBeanPostProcessor.BugTrackProducerPostProcessor<String, String>()
    whenever(factory.postProcessors).thenReturn(listOf(pp))
    val processor = BugTrackKafkaProducerBeanPostProcessor()

    val result = processor.postProcessAfterInitialization(factory, "kafkaProducerFactory")

    assertSame(factory, result, "BPP must return the same bean, not a replacement")
  }

  @Test
  fun `registered post-processor wraps producers via BugTrackKafkaProducer wrap`() {
    val pp = BugTrackKafkaProducerBeanPostProcessor.BugTrackProducerPostProcessor<String, String>()
    val raw = mock<Producer<String, String>>()

    val wrapped = pp.apply(raw)

    assertTrue(java.lang.reflect.Proxy.isProxyClass(wrapped.javaClass))
  }

  @Test
  fun `integrates with DefaultKafkaProducerFactory addPostProcessor contract`() {
    // Sanity check against the real Spring Kafka API surface — DefaultKafkaProducerFactory
    // honors addPostProcessor and exposes it via getPostProcessors().
    val factory = DefaultKafkaProducerFactory<String, String>(emptyMap())
    val processor = BugTrackKafkaProducerBeanPostProcessor()

    processor.postProcessAfterInitialization(factory, "kafkaProducerFactory")

    assertEquals(1, factory.postProcessors.size)
    assertTrue(
      factory.postProcessors.first()
        is BugTrackKafkaProducerBeanPostProcessor.BugTrackProducerPostProcessor<*, *>,
    )
  }
}
