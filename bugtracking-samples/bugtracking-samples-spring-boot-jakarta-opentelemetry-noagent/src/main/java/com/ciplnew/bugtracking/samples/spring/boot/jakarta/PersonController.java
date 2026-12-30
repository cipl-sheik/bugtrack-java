package com.ciplnew.bugtracking.samples.spring.boot.jakarta;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.BugTrack;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/person/")
public class PersonController {
  private final PersonService personService;
  private final Tracer tracer;
  private static final Logger LOGGER = LoggerFactory.getLogger(PersonController.class);

  public PersonController(PersonService personService, Tracer tracer) {
    this.personService = personService;
    this.tracer = tracer;
  }

  @GetMapping("{id}")
  @WithSpan("personSpanThroughOtelAnnotation")
  Person person(@PathVariable Long id) {
    BugTrack.addFeatureFlag("outer-feature-flag", true);
    Span span = tracer.spanBuilder("spanCreatedThroughOtelApi").startSpan();
    try (final @NotNull Scope spanScope = span.makeCurrent()) {
      BugTrack.setAttribute("user.type", "admin");
      BugTrack.setAttribute("feature.version", 2);
      BugTrack.setAttribute("debug.enabled", true);
      BugTrack.logger().warn("warn BugTrack logging");
      BugTrack.logger().error("error BugTrack logging");
      BugTrack.logger().info("hello %s %s", "there", "world!");
      BugTrack.addFeatureFlag("inner-feature-flag", true);
      ISpan currentSpan = BugTrack.getSpan();
      ISpan bugtrackingSpan = currentSpan.startChild("spanCreatedThroughBugTrackApi");
      try {
        LOGGER.error("Trying person with id={}", id, new RuntimeException("error while loading"));
        throw new IllegalArgumentException("Something went wrong [id=" + id + "]");
      } finally {
        bugtrackingSpan.finish();
      }
    } finally {
      span.end();
    }
  }

  @PostMapping
  Person create(@RequestBody Person person) {
    Span span = tracer.spanBuilder("spanCreatedThroughOtelApi").startSpan();
    try (final @NotNull Scope spanScope = span.makeCurrent()) {
      ISpan bugtrackingSpan = BugTrack.getSpan().startChild("spanCreatedThroughBugTrackApi");
      try {
        return personService.create(person);
      } finally {
        bugtrackingSpan.finish();
      }
    } finally {
      span.end();
    }
  }
}
