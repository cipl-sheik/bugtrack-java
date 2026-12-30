package com.ciplnew.bugtracking.spring.boot4.otlpintegrationtest

import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.opentelemetry.otlp.OpenTelemetryOtlpEventProcessor
import com.ciplnew.bugtracking.spring7.tracing.BugTrackSpan
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.restclient.RestTemplateBuilder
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

@SpringBootApplication
@EnableCaching
class IntegrationTestApplication {
  // Built from Spring Boot's builders, which BugTrack customizes to trace outgoing requests.
  @Bean fun restTemplate(builder: RestTemplateBuilder): RestTemplate = builder.build()

  @Bean fun restClient(builder: RestClient.Builder): RestClient = builder.build()

  @Bean fun webClient(builder: WebClient.Builder): WebClient = builder.build()

  // Links events to the OpenTelemetry span that's current when they happen.
  @Bean
  fun otlpEventProcessor() =
    BugTrack.OptionsConfiguration<BugTrackOptions> {
      it.addEventProcessor(OpenTelemetryOtlpEventProcessor())
    }
}

/**
 * The URL of [path] on this app, which listens on a random port. Only works on a request thread,
 * because it reads the address from the current request.
 */
fun selfUrl(path: String): String =
  ServletUriComponentsBuilder.fromCurrentContextPath().path(path).toUriString()

class Person(var firstName: String? = null, var lastName: String? = null)

@RestController
@RequestMapping("/person/")
class PersonController(private val personService: PersonService) {
  private val logger = LoggerFactory.getLogger(PersonController::class.java)

  /** Reports to BugTrack through every API an app uses, then fails the request. */
  @GetMapping("{id}")
  fun person(@PathVariable("id") id: Long): Person {
    BugTrack.addFeatureFlag("transaction-feature-flag", true)
    val bugtrackingSpan = BugTrack.getSpan()!!.startChild("spanCreatedThroughBugTrackApi")
    try {
      BugTrack.setAttribute("user.type", "admin")
      BugTrack.setAttribute("feature.version", 2)
      BugTrack.setAttribute("debug.enabled", true)
      BugTrack.logger().warn("warn BugTrack logging")
      BugTrack.logger().error("error BugTrack logging")
      BugTrack.logger().info("hello %s %s", "there", "world!")
      BugTrack.addFeatureFlag("my-feature-flag", true)
      logger.error("Trying person with id={}", id, RuntimeException("error while loading"))
      throw IllegalArgumentException("Something went wrong [id=$id]")
    } finally {
      bugtrackingSpan.finish()
    }
  }

  @PostMapping
  fun create(@RequestBody person: Person): Person {
    val bugtrackingSpan = BugTrack.getSpan()!!.startChild("spanCreatedThroughBugTrackApi")
    try {
      return personService.create(person)
    } finally {
      bugtrackingSpan.finish()
    }
  }
}

@Service
@BugTrackSpan
class PersonService(private val jdbcTemplate: JdbcTemplate) {
  fun create(person: Person): Person {
    jdbcTemplate.update(
      "insert into person (firstName, lastName) values (?, ?)",
      person.firstName,
      person.lastName,
    )
    return person
  }
}
