package com.ciplnew.bugtracking.samples.netflix.dgs;

import com.netflix.graphql.dgs.exceptions.DefaultDataFetcherExceptionHandler;
import com.ciplnew.bugtracking.graphql.BugTrackGenericDataFetcherExceptionHandler;
import com.ciplnew.bugtracking.graphql.BugTrackInstrumentation;
import com.ciplnew.bugtracking.spring.graphql.BugTrackDgsSubscriptionHandler;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class NetlixDgsApplication {

  public static void main(String[] args) {
    SpringApplication.run(NetlixDgsApplication.class, args);
  }

  @Bean
  BugTrackInstrumentation bugtrackingInstrumentation() {
    return new BugTrackInstrumentation(new BugTrackDgsSubscriptionHandler(), true);
  }

  @Bean
  BugTrackGenericDataFetcherExceptionHandler bugtrackingDataFetcherExceptionHandler() {
    // delegate to default Netflix DGS exception handler
    return new BugTrackGenericDataFetcherExceptionHandler(new DefaultDataFetcherExceptionHandler());
  }
}
