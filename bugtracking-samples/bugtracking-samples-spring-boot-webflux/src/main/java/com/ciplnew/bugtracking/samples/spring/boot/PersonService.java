package com.ciplnew.bugtracking.samples.spring.boot;

import com.ciplnew.bugtracking.BugTrack;
import java.time.Duration;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class PersonService {

  Mono<Person> create(Person person) {
    return Mono.delay(Duration.ofMillis(100))
        .doOnNext(__ -> BugTrack.captureMessage("Creating person"))
        .map(__ -> person);
  }
}
