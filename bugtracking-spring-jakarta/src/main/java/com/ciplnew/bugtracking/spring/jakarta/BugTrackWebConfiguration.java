package com.ciplnew.bugtracking.spring.jakarta;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.BugTrackOptions;
import org.jetbrains.annotations.NotNull;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.annotation.Order;

/** Registers Spring Web specific BugTrack beans. */
@Configuration(proxyBeanMethods = false)
@Open
public class BugTrackWebConfiguration {

  @Bean
  @Lazy
  @Order(0)
  public @NotNull HttpServletRequestBugTrackUserProvider httpServletRequestBugTrackUserProvider(
      final @NotNull BugTrackOptions bugtrackOptions) {
    return new HttpServletRequestBugTrackUserProvider(bugtrackOptions);
  }
}
