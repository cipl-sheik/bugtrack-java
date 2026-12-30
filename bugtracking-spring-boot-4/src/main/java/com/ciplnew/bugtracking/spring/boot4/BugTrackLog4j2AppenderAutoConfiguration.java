package com.ciplnew.bugtracking.spring.boot4;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.log4j2.BugTrackAppender;
import org.apache.logging.log4j.core.LoggerContext;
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
@ConditionalOnProperty(
    name = "bugtracking.logging.enabled",
    havingValue = "true",
    matchIfMissing = false)
@ConditionalOnBean(BugTrackProperties.class)
public class BugTrackLog4j2AppenderAutoConfiguration {

  @Bean
  public @NotNull BugTrackLog4j2Initializer bugtrackingLog4j2Initializer(
      final @NotNull BugTrackProperties bugtrackingProperties) {
    return new BugTrackLog4j2Initializer(bugtrackingProperties);
  }
}
