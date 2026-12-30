package com.ciplnew.bugtracking.samples.spring.boot.jakarta;

import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.BugTrack;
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
  private static final Logger LOGGER = LoggerFactory.getLogger(PersonController.class);

  public PersonController(PersonService personService) {
    this.personService = personService;
  }

  @GetMapping("{id}")
  Person person(@PathVariable Long id) {
    BugTrack.addFeatureFlag("transaction-feature-flag", true);
    ISpan currentSpan = BugTrack.getSpan();
    ISpan bugtrackingSpan = currentSpan.startChild("spanCreatedThroughBugTrackApi");
    try {
      BugTrack.setAttribute("user.type", "admin");
      BugTrack.setAttribute("feature.version", 2);
      BugTrack.setAttribute("debug.enabled", true);
      BugTrack.logger().warn("warn BugTrack logging");
      BugTrack.logger().error("error BugTrack logging");
      BugTrack.logger().info("hello %s %s", "there", "world!");
      BugTrack.addFeatureFlag("my-feature-flag", true);
      LOGGER.error("Trying person with id={}", id, new RuntimeException("error while loading"));
      throw new IllegalArgumentException("Something went wrong [id=" + id + "]");
    } finally {
      bugtrackingSpan.finish();
    }
  }

  @PostMapping
  Person create(@RequestBody Person person) {
    ISpan currentSpan = BugTrack.getSpan();
    ISpan bugtrackingSpan = currentSpan.startChild("spanCreatedThroughBugTrackApi");
    try {
      return personService.create(person);
    } finally {
      bugtrackingSpan.finish();
    }
  }
}
