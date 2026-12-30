package com.ciplnew.bugtracking.spring.boot.jakarta.otelnoagentintegrationtest

import io.opentelemetry.api.OpenTelemetry
import io.opentelemetry.api.trace.Tracer
import io.opentelemetry.instrumentation.annotations.WithSpan
import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackSpan
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.web.client.RestTemplateBuilder
import org.springframework.cache.annotation.EnableCaching
import org.springframework.context.annotation.Bean
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestTemplate
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.servlet.support.ServletUriComponentsBuilder

// Classes and methods are open because Spring proxies them and this module doesn't apply the
// kotlin-spring plugin.

@SpringBootApplication
@EnableCaching
open class IntegrationTestApplication {
  // Built from Spring Boot's builders, which BugTrack customizes to trace outgoing requests.
  @Bean open fun restTemplate(builder: RestTemplateBuilder): RestTemplate = builder.build()

  @Bean open fun restClient(builder: RestClient.Builder): RestClient = builder.build()

  @Bean open fun webClient(builder: WebClient.Builder): WebClient = builder.build()

  @Bean
  open fun tracer(openTelemetry: OpenTelemetry): Tracer =
    openTelemetry.getTracer("integration-test")
}

/**
 * The URL of [path] on this app, which listens on a random port. Only works on a request thread,
 * because it reads the address from the current request.
 */
fun selfUrl(path: String): String =
  ServletUriComponentsBuilder.fromCurrentContextPath().path(path).toUriString()

open class Person(var firstName: String? = null, var lastName: String? = null)

@RestController
@RequestMapping("/person/")
open class PersonController(private val personService: PersonService, private val tracer: Tracer) {
  private val logger = LoggerFactory.getLogger(PersonController::class.java)

  /**
   * Nests a span from an OpenTelemetry annotation, one from the OpenTelemetry API and one from the
   * BugTrack API, each with its own feature flags, then fails the request.
   */
  @GetMapping("{id}")
  @WithSpan("personSpanThroughOtelAnnotation")
  open fun person(@PathVariable("id") id: Long): Person {
    BugTrack.addFeatureFlag("outer-feature-flag", true)
    val span = tracer.spanBuilder("spanCreatedThroughOtelApi").startSpan()
    try {
      span.makeCurrent().use {
        BugTrack.setAttribute("user.type", "admin")
        BugTrack.setAttribute("feature.version", 2)
        BugTrack.setAttribute("debug.enabled", true)
        BugTrack.logger().warn("warn BugTrack logging")
        BugTrack.logger().error("error BugTrack logging")
        BugTrack.logger().info("hello %s %s", "there", "world!")
        BugTrack.addFeatureFlag("inner-feature-flag", true)
        val bugtrackingSpan = BugTrack.getSpan()!!.startChild("spanCreatedThroughBugTrackApi")
        try {
          logger.error("Trying person with id={}", id, RuntimeException("error while loading"))
          throw IllegalArgumentException("Something went wrong [id=$id]")
        } finally {
          bugtrackingSpan.finish()
        }
      }
    } finally {
      span.end()
    }
  }

  @PostMapping
  open fun create(@RequestBody person: Person): Person {
    val span = tracer.spanBuilder("spanCreatedThroughOtelApi").startSpan()
    try {
      span.makeCurrent().use {
        val bugtrackingSpan = BugTrack.getSpan()!!.startChild("spanCreatedThroughBugTrackApi")
        try {
          return personService.create(person)
        } finally {
          bugtrackingSpan.finish()
        }
      }
    } finally {
      span.end()
    }
  }
}

@Service
@BugTrackSpan
open class PersonService(private val jdbcTemplate: JdbcTemplate) {
  open fun create(person: Person): Person {
    jdbcTemplate.update(
      "insert into person (firstName, lastName) values (?, ?)",
      person.firstName,
      person.lastName,
    )
    return person
  }
}
