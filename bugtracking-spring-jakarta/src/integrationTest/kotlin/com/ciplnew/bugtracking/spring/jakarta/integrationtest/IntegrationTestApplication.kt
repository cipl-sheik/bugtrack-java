package com.ciplnew.bugtracking.spring.jakarta.integrationtest

import com.ciplnew.bugtracking.BugTrack
import com.ciplnew.bugtracking.spring.jakarta.EnableBugTrack
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTracingFilter
import jakarta.servlet.Filter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.config.annotation.EnableWebMvc
import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer

// Classes and methods are open because Spring proxies them and this module doesn't apply the
// kotlin-spring plugin.

/** Sets the app up the way a WAR does, for the servlet container to start. */
class AppInitializer : AbstractAnnotationConfigDispatcherServletInitializer() {
  override fun getRootConfigClasses(): Array<Class<*>> = arrayOf(AppConfig::class.java)

  override fun getServletConfigClasses(): Array<Class<*>> = arrayOf(WebConfig::class.java)

  override fun getServletMappings(): Array<String> = arrayOf("/*")

  // Creates BugTrack transactions around incoming requests.
  override fun getServletFilters(): Array<Filter> = arrayOf(BugTrackTracingFilter())
}

// The DSN and the traces path come from system properties, and the other options from
// bugtracking.properties, all of which BugTrack reads as external configuration.
@Configuration @EnableBugTrack(dsn = "", sendDefaultPii = true) open class AppConfig

// Declares the controllers rather than scanning for them, which would also pick up AppConfig and
// initialize BugTrack a second time in the servlet's context.
@Configuration
@EnableWebMvc
open class WebConfig {
  @Bean open fun personController() = PersonController()

  @Bean open fun metricController() = MetricController()
}

open class Person(var firstName: String? = null, var lastName: String? = null)

@RestController
@RequestMapping("/person/")
open class PersonController {
  /** Reports to BugTrack through every API an app uses, then fails the request. */
  @GetMapping("{id}")
  open fun person(@PathVariable("id") id: Long): Person {
    BugTrack.setAttribute("user.type", "admin")
    BugTrack.setAttribute("feature.version", 2)
    BugTrack.setAttribute("debug.enabled", true)
    BugTrack.logger().warn("warn BugTrack logging")
    BugTrack.logger().error("error BugTrack logging")
    BugTrack.logger().info("hello %s %s", "there", "world!")
    BugTrack.addFeatureFlag("my-feature-flag", true)
    throw IllegalArgumentException("Something went wrong [id=$id]")
  }

  @PostMapping open fun create(@RequestBody person: Person): Person = person
}
