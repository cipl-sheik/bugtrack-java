package com.ciplnew.bugtracking.samples.spring.boot.jakarta;

import com.ciplnew.bugtracking.BugTrack;
import java.time.Duration;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
public class PersonService {

  Mono<Person> create(Person person) {
    return Mono.delay(Duration.ofMillis(100))
        .publishOn(Schedulers.boundedElastic())
        .doOnNext(__ -> {
          BugTrack.captureMessage("Creating person");
        })
        .map(__ -> person);
  }
}
