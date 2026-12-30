package com.ciplnew.bugtracking.spring.jakarta.mvc

import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.ITransportFactory
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.SpanDataConvention
import com.ciplnew.bugtracking.SpanStatus
import com.ciplnew.bugtracking.checkEvent
import com.ciplnew.bugtracking.checkTransaction
import com.ciplnew.bugtracking.spring.jakarta.EnableBugTrack
import com.ciplnew.bugtracking.spring.jakarta.BugTrackExceptionResolver
import com.ciplnew.bugtracking.spring.jakarta.BugTrackSpringFilter
import com.ciplnew.bugtracking.spring.jakarta.BugTrackTaskDecorator
import com.ciplnew.bugtracking.spring.jakarta.BugTrackUserFilter
import com.ciplnew.bugtracking.spring.jakarta.BugTrackUserProvider
import com.ciplnew.bugtracking.spring.jakarta.SpringSecurityBugTrackUserProvider
import com.ciplnew.bugtracking.spring.jakarta.exception.BugTrackCaptureExceptionParameter
import com.ciplnew.bugtracking.spring.jakarta.exception.BugTrackCaptureExceptionParameterConfiguration
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackSpanClientWebRequestFilter
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTracingConfiguration
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTracingFilter
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTransaction
import com.ciplnew.bugtracking.transport.ITransport
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.TimeUnit
import kotlin.test.BeforeTest
import kotlin.test.Test
import org.assertj.core.api.Assertions.assertThat
import org.awaitility.Awaitility
import org.awaitility.kotlin.await
import org.junit.AfterClass
import org.junit.BeforeClass
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Lazy
import org.springframework.core.Ordered
import org.springframework.core.env.Environment
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.security.crypto.factory.PasswordEncoderFactories
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.provisioning.InMemoryUserDetailsManager
import org.springframework.security.web.SecurityFilterChain
import org.springframework.stereotype.Service
import org.springframework.test.context.junit4.SpringRunner
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.reactive.function.client.ExchangeFilterFunctions
import org.springframework.web.reactive.function.client.WebClient

@RunWith(SpringRunner::class)
@SpringBootTest(classes = [App::class], webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BugTrackSpringIntegrationTest {

  companion object {
    @BeforeClass
    fun `configure awaitlity`() {
      Awaitility.setDefaultTimeout(500, TimeUnit.MILLISECONDS)
    }

    @AfterClass
    fun `reset awaitility`() {
      Awaitility.reset()
    }
  }

  @Autowired lateinit var transport: ITransport

  @Autowired lateinit var someService: SomeService

  @Autowired lateinit var anotherService: AnotherService

  @Autowired lateinit var scopes: IScopes

  @LocalServerPort var port: Int? = null

  @BeforeTest
  fun `reset mocks`() {
    reset(transport)
  }

  @Test
  fun `attaches request and user information to BugTrackEvents`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")
    val headers = HttpHeaders()
    headers["X-FORWARDED-FOR"] = listOf("169.128.0.1")
    val entity = HttpEntity<Void>(headers)

    restTemplate.exchange("http://localhost:$port/hello", HttpMethod.GET, entity, Void::class.java)

    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { event ->
            assertThat(event.request).isNotNull()
            assertThat(event.request!!.url).isEqualTo("http://localhost:$port/hello")
            assertThat(event.user).isNotNull()
            assertThat(event.user!!.username).isEqualTo("user")
            assertThat(event.user!!.ipAddress).isEqualTo("169.128.0.1")
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `attaches request body to BugTrackEvents`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")
    val headers = HttpHeaders().apply { this.contentType = MediaType.APPLICATION_JSON }
    val httpEntity = HttpEntity("""{"body":"content"}""", headers)
    restTemplate.exchange(
      "http://localhost:$port/bodyAsParam",
      HttpMethod.POST,
      httpEntity,
      Void::class.java,
    )

    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { event ->
            assertThat(event.request).isNotNull()
            assertThat(event.request!!.data).isEqualTo("""{"body":"content"}""")
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `attaches request body to BugTrackEvents on empty ControllerMethod Params`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")
    val headers = HttpHeaders().apply { this.contentType = MediaType.APPLICATION_JSON }
    val httpEntity = HttpEntity("""{"body":"content"}""", headers)
    restTemplate.exchange(
      "http://localhost:$port/body",
      HttpMethod.POST,
      httpEntity,
      Void::class.java,
    )

    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { event ->
            assertThat(event.request).isNotNull()
            assertThat(event.request!!.data).isEqualTo("""{"body":"content"}""")
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `attaches first ip address if multiple addresses exist in a header`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")
    val headers = HttpHeaders()
    headers["X-FORWARDED-FOR"] = listOf("169.128.0.1, 192.168.0.1")
    val entity = HttpEntity<Void>(headers)

    restTemplate.exchange("http://localhost:$port/hello", HttpMethod.GET, entity, Void::class.java)

    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { event ->
            assertThat(event.user).isNotNull()
            assertThat(event.user!!.ipAddress).isEqualTo("169.128.0.1")
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `sends events for unhandled exceptions`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")

    restTemplate.getForEntity("http://localhost:$port/throws", String::class.java)

    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { event ->
            assertThat(event.exceptions).isNotNull().isNotEmpty
            val ex = event.exceptions!!.first()
            assertThat(ex.value).isEqualTo("something went wrong")
            assertThat(ex.mechanism).isNotNull()
            assertThat(ex.mechanism!!.isHandled).isFalse()
            assertThat(ex.mechanism!!.type).isEqualTo(BugTrackExceptionResolver.MECHANISM_TYPE)
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `attaches transaction name to events`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")

    restTemplate.getForEntity("http://localhost:$port/throws", String::class.java)

    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { event -> assertThat(event.transaction).isEqualTo("GET /throws") },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `does not send events for handled exceptions`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")

    restTemplate.getForEntity("http://localhost:$port/throws-handled", String::class.java)

    await.atMost(3, TimeUnit.SECONDS).during(Duration.ofSeconds(2)).untilAsserted {
      verify(transport, never())
        .send(checkEvent { event -> assertThat(event).isNotNull() }, anyOrNull())
    }
  }

  @Test
  fun `calling a method annotated with @BugTrackCaptureException captures exception`() {
    val exception = java.lang.RuntimeException("test exception")
    anotherService.aMethodThatTakesAnException(exception)
    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { assertThat(it.exceptions!!.first().value).isEqualTo(exception.message) },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `calling a method annotated with @BugTrackCaptureException captures exception in later param`() {
    val exception = java.lang.RuntimeException("test exception")
    anotherService.aMethodThatTakesAnExceptionAsLaterParam("a", "b", exception)
    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { assertThat(it.exceptions!!.first().value).isEqualTo(exception.message) },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `calling a method annotated with @BugTrackTransaction creates transaction`() {
    someService.aMethod()
    await.untilAsserted {
      verify(transport)
        .send(checkTransaction { assertThat(it.status).isEqualTo(SpanStatus.OK) }, anyOrNull())
    }
  }

  @Test
  fun `calling a method annotated with @BugTrackTransaction throwing exception associates BugTrack event with transaction`() {
    try {
      someService.aMethodThrowing()
    } catch (e: Exception) {
      scopes.captureException(e)
    }
    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent {
            assertThat(it.contexts.trace).isNotNull
            assertThat(it.contexts.trace!!.operation).isEqualTo("bean")
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `calling a method annotated with @BugTrackTransaction, where an inner span is created within transaction, throwing exception associates BugTrack event with inner span`() {
    try {
      someService.aMethodWithInnerSpanThrowing()
    } catch (e: Exception) {
      scopes.captureException(e)
    }
    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent {
            assertThat(it.contexts.trace).isNotNull
            assertThat(it.contexts.trace!!.operation).isEqualTo("child-op")
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `sets user on transaction`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")

    restTemplate.getForEntity("http://localhost:$port/hello", String::class.java)

    // transactions are sent after response is returned
    await.untilAsserted {
      verify(transport)
        .send(
          checkTransaction { transaction ->
            assertThat(transaction.user).isNotNull()
            assertThat(transaction.user!!.username).isEqualTo("user")
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `scope is applied to events triggered in async methods`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")

    restTemplate.getForEntity("http://localhost:$port/callable", String::class.java)

    await.untilAsserted {
      verify(transport)
        .send(
          checkEvent { event ->
            assertThat(event.message!!.formatted)
              .isEqualTo("this message should be in the scope of the request")
            assertThat(event.request).isNotNull()
            assertThat(event.request!!.url).isEqualTo("http://localhost:$port/callable")
          },
          anyOrNull(),
        )
    }
  }

  @Test
  fun `WebClient http request execution is turned into a span`() {
    val restTemplate = TestRestTemplate().withBasicAuth("user", "password")

    restTemplate.getForEntity("http://localhost:$port/webClient", String::class.java)

    // transactions are sent after response is returned
    await.untilAsserted {
      verify(transport)
        .send(
          checkTransaction { transaction ->
            assertThat(transaction.spans).hasSize(1)
            val span = transaction.spans.first()
            assertThat(span.op).isEqualTo("http.client")
            assertThat(span.description)
              .isEqualTo("GET http://[Filtered]:[Filtered]@localhost:$port/hello")
            assertThat(span.data?.get(SpanDataConvention.HTTP_STATUS_CODE_KEY)).isEqualTo(200)
            assertThat(span.status).isEqualTo(SpanStatus.OK)
          },
          anyOrNull(),
        )
    }
  }
}

@SpringBootApplication
@EnableBugTrack(
  dsn = "http://key@localhost/proj",
  sendDefaultPii = true,
  maxRequestBodySize = BugTrackOptions.RequestSize.MEDIUM,
)
@Import(BugTrackTracingConfiguration::class, BugTrackCaptureExceptionParameterConfiguration::class)
open class App {

  @Bean
  open fun mockTransportFactory(transport: ITransport): ITransportFactory {
    val factory = mock<ITransportFactory>()
    whenever(factory.create(any(), any())).thenReturn(transport)
    return factory
  }

  @Bean open fun mockTransport() = mock<ITransport>()

  @Bean open fun tracesSamplerCallback() = BugTrackOptions.TracesSamplerCallback { 1.0 }

  @Bean
  open fun springSecurityBugTrackUserProvider(bugtrackingOptions: BugTrackOptions) =
    SpringSecurityBugTrackUserProvider(bugtrackingOptions)

  @Bean
  open fun bugtrackingUserFilter(scopes: IScopes, @Lazy bugtrackingUserProviders: List<BugTrackUserProvider>) =
    FilterRegistrationBean<BugTrackUserFilter>().apply {
      this.filter = BugTrackUserFilter(scopes, bugtrackingUserProviders)
      this.order = Ordered.LOWEST_PRECEDENCE
    }

  @Bean
  open fun bugtrackingSpringFilter(scopes: IScopes) =
    FilterRegistrationBean<BugTrackSpringFilter>().apply {
      this.filter = BugTrackSpringFilter(scopes)
      this.order = Ordered.HIGHEST_PRECEDENCE
    }

  @Bean
  open fun bugtrackingTracingFilter(scopes: IScopes) =
    FilterRegistrationBean<BugTrackTracingFilter>().apply {
      this.filter = BugTrackTracingFilter(scopes)
      this.order = Ordered.HIGHEST_PRECEDENCE + 1 // must run after BugTrackSpringFilter
    }

  @Bean open fun bugtrackingTaskDecorator() = BugTrackTaskDecorator()

  @Bean
  open fun webClient(scopes: IScopes): WebClient {
    return WebClient.builder()
      .filter(ExchangeFilterFunctions.basicAuthentication("user", "password"))
      .filter(BugTrackSpanClientWebRequestFilter(scopes))
      .build()
  }
}

@Service
open class AnotherService {
  @BugTrackCaptureExceptionParameter open fun aMethodThatTakesAnException(e: Exception) {}

  @BugTrackCaptureExceptionParameter
  open fun aMethodThatTakesAnExceptionAsLaterParam(a: String, b: String, e: Exception) {}
}

@Service
open class SomeService {

  @BugTrackTransaction(operation = "bean")
  open fun aMethod() {
    Thread.sleep(100)
  }

  @BugTrackTransaction(operation = "bean")
  open fun aMethodThrowing() {
    throw RuntimeException("oops")
  }

  @BugTrackTransaction(operation = "bean")
  open fun aMethodWithInnerSpanThrowing() {
    val span = BugTrack.getSpan()!!.startChild("child-op")
    try {
      throw RuntimeException("oops")
    } catch (e: Exception) {
      span.status = SpanStatus.INTERNAL_ERROR
      span.throwable = e
      throw e
    } finally {
      span.finish()
    }
  }
}

@RestController
class HelloController(private val webClient: WebClient, private val env: Environment) {

  @GetMapping("/hello")
  fun hello(): String {
    BugTrack.captureMessage("hello")
    return "hello"
  }

  @PostMapping("/body")
  fun body() {
    BugTrack.captureMessage("body")
  }

  @PostMapping("/bodyAsParam")
  fun bodyWithReadingBodyInController(@RequestBody body: String) {
    BugTrack.captureMessage("body")
  }

  @GetMapping("/throws")
  fun throws() {
    throw RuntimeException("something went wrong")
  }

  @GetMapping("/throws-handled")
  fun throwsHandled() {
    throw CustomException("handled exception")
  }

  @GetMapping("/callable")
  fun callable(): Callable<String> {
    return Callable {
      BugTrack.captureMessage("this message should be in the scope of the request")
      "from callable"
    }
  }

  @GetMapping("/webClient")
  fun webClient(): String? {
    return webClient
      .get()
      .uri("http://user:password@localhost:${env.getProperty("local.server.port")}/hello")
      .retrieve()
      .bodyToMono(String::class.java)
      .block()
  }
}

class CustomException(message: String) : RuntimeException(message)

@ControllerAdvice
class ExceptionHandlers {

  @ExceptionHandler(CustomException::class)
  fun handle(e: CustomException) = ResponseEntity.badRequest().build<Void>()
}

@Configuration
open class SecurityConfiguration {

  @Bean
  open fun userDetailsService(): InMemoryUserDetailsManager {
    val encoder: PasswordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder()
    val user: UserDetails =
      User.builder()
        .passwordEncoder { rawPassword -> encoder.encode(rawPassword) }
        .username("user")
        .password("password")
        .roles("USER")
        .build()
    return InMemoryUserDetailsManager(user)
  }

  @Bean
  @Throws(Exception::class)
  open fun filterChain(http: HttpSecurity): SecurityFilterChain {
    http.csrf().disable().authorizeRequests().anyRequest().authenticated().and().httpBasic()

    return http.build()
  }
}
