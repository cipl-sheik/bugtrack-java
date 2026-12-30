package com.ciplnew.bugtracking.spring.boot.jakarta;

import ch.qos.logback.classic.LoggerContext;
import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.logback.BugTrackAppender;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Auto-configures {@link BugTrackAppender}. */
@Configuration(proxyBeanMethods = false)
@Open
@ConditionalOnClass({LoggerContext.class, BugTrackAppender.class})
@ConditionalOnProperty(name = "bugtrack.logging.enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnBean(BugTrackProperties.class)
public class BugTrackLogbackAppenderAutoConfiguration {

  @Bean
  public @NotNull BugTrackLogbackInitializer bugtrackLogbackInitializer(
      final @NotNull BugTrackProperties bugtrackProperties) {
    return new BugTrackLogbackInitializer(bugtrackProperties);
  }
}
