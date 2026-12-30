package com.ciplnew.bugtracking.spring.boot4;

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
@ConditionalOnProperty(name = "bugtracking.logging.enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnBean(BugTrackProperties.class)
public class BugTrackLogbackAppenderAutoConfiguration {

  @Bean
  public @NotNull BugTrackLogbackInitializer bugtrackingLogbackInitializer(
      final @NotNull BugTrackProperties bugtrackingProperties) {
    return new BugTrackLogbackInitializer(bugtrackingProperties);
  }
}
