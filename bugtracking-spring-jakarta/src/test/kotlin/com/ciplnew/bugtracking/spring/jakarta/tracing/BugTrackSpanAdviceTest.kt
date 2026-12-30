package com.ciplnew.bugtracking.spring.jakarta.tracing

import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.Scope
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.BugTrackTracer
import com.ciplnew.bugtracking.SpanStatus
import com.ciplnew.bugtracking.TransactionContext
import java.lang.RuntimeException
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.EnableAspectJAutoProxy
import org.springframework.context.annotation.Import
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig
import org.springframework.test.context.junit4.SpringRunner

@RunWith(SpringRunner::class)
@SpringJUnitConfig(BugTrackSpanAdviceTest.Config::class)
class BugTrackSpanAdviceTest {

  @Autowired lateinit var sampleService: SampleService

  @Autowired lateinit var classAnnotatedSampleService: ClassAnnotatedSampleService

  @Autowired
  lateinit var classAnnotatedWithOperationSampleService: ClassAnnotatedWithOperationSampleService

  @Autowired lateinit var scopes: IScopes

  @BeforeTest
  fun setup() {
    whenever(scopes.options).thenReturn(BugTrackOptions())
  }

  @Test
  fun `when class is annotated with @BugTrackSpan, every method call attaches span to existing transaction`() {
    val scope = Scope(BugTrackOptions())
    val tx = BugTrackTracer(TransactionContext("aTransaction", "op"), scopes)
    scope.setTransaction(tx)

    whenever(scopes.span).thenReturn(tx)
    val result = classAnnotatedSampleService.hello()
    assertEquals(1, result)
    assertEquals(1, tx.spans.size)
    assertNull(tx.spans.first().description)
    assertEquals("auto.function.spring_jakarta.advice", tx.spans.first().spanContext.origin)
    assertEquals("ClassAnnotatedSampleService.hello", tx.spans.first().operation)
  }

  @Test
  fun `when class is annotated with @BugTrackSpan with operation set, every method call attaches span to existing transaction`() {
    val scope = Scope(BugTrackOptions())
    val tx = BugTrackTracer(TransactionContext("aTransaction", "op"), scopes)
    scope.setTransaction(tx)

    whenever(scopes.span).thenReturn(tx)
    val result = classAnnotatedWithOperationSampleService.hello()
    assertEquals(1, result)
    assertEquals(1, tx.spans.size)
    assertNull(tx.spans.first().description)
    assertEquals("my-op", tx.spans.first().operation)
  }

  @Test
  fun `when method is annotated with @BugTrackSpan with properties set, attaches span to existing transaction`() {
    val scope = Scope(BugTrackOptions())
    val tx = BugTrackTracer(TransactionContext("aTransaction", "op"), scopes)
    scope.setTransaction(tx)

    whenever(scopes.span).thenReturn(tx)
    val result = sampleService.methodWithSpanDescriptionSet()
    assertEquals(1, result)
    assertEquals(1, tx.spans.size)
    assertEquals("customName", tx.spans.first().description)
    assertEquals("bean", tx.spans.first().operation)
  }

  @Test
  fun `when method is annotated with @BugTrackSpan without properties set, attaches span to existing transaction and sets Span description as className dot methodName`() {
    val scope = Scope(BugTrackOptions())
    val tx = BugTrackTracer(TransactionContext("aTransaction", "op"), scopes)
    scope.setTransaction(tx)

    whenever(scopes.span).thenReturn(tx)
    val result = sampleService.methodWithoutSpanDescriptionSet()
    assertEquals(2, result)
    assertEquals(1, tx.spans.size)
    assertEquals("SampleService.methodWithoutSpanDescriptionSet", tx.spans.first().operation)
    assertNull(tx.spans.first().description)
  }

  @Test
  fun `when method is annotated with @BugTrackSpan and returns, attached span has status OK`() {
    val scope = Scope(BugTrackOptions())
    val tx = BugTrackTracer(TransactionContext("aTransaction", "op"), scopes)
    scope.setTransaction(tx)

    whenever(scopes.span).thenReturn(tx)
    sampleService.methodWithSpanDescriptionSet()
    assertEquals(SpanStatus.OK, tx.spans.first().status)
  }

  @Test
  fun `when method is annotated with @BugTrackSpan and throws exception, attached span has throwable set and INTERNAL_ERROR status`() {
    val scope = Scope(BugTrackOptions())
    val tx = BugTrackTracer(TransactionContext("aTransaction", "op"), scopes)
    scope.setTransaction(tx)

    whenever(scopes.span).thenReturn(tx)
    var throwable: Throwable? = null
    try {
      sampleService.methodThrowingException()
    } catch (e: Exception) {
      throwable = e
    }
    assertEquals(SpanStatus.INTERNAL_ERROR, tx.spans.first().status)
    assertEquals(throwable, tx.spans.first().throwable)
  }

  @Test
  fun `when method is annotated with @BugTrackSpan and there is no active transaction, span is not created and method is executed`() {
    whenever(scopes.span).thenReturn(null)
    val result = sampleService.methodWithSpanDescriptionSet()
    assertEquals(1, result)
  }

  @Configuration
  @EnableAspectJAutoProxy(proxyTargetClass = true)
  @Import(BugTrackTracingConfiguration::class)
  open class Config {

    @Bean open fun sampleService() = SampleService()

    @Bean open fun classAnnotatedSampleService() = ClassAnnotatedSampleService()

    @Bean
    open fun classAnnotatedWithOperationSampleService() = ClassAnnotatedWithOperationSampleService()

    @Bean
    open fun scopes(): IScopes {
      val scopes = mock<IScopes>()
      BugTrack.setCurrentScopes(scopes)
      return scopes
    }
  }

  open class SampleService {

    @BugTrackSpan(description = "customName", operation = "bean")
    open fun methodWithSpanDescriptionSet() = 1

    @BugTrackSpan open fun methodWithoutSpanDescriptionSet() = 2

    @BugTrackSpan
    open fun methodThrowingException() {
      throw RuntimeException("ex")
    }
  }

  @BugTrackSpan
  open class ClassAnnotatedSampleService {

    open fun hello() = 1
  }

  @BugTrackSpan(operation = "my-op")
  open class ClassAnnotatedWithOperationSampleService {

    open fun hello() = 1
  }
}
