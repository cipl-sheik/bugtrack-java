package com.ciplnew.bugtracking.spring.boot4;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.logback.BugTrackAppender;
import com.ciplnew.bugtracking.util.Objects;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.GenericApplicationListener;
import org.springframework.core.ResolvableType;

/** Registers {@link BugTrackAppender} after Spring context gets refreshed. */
@Open
public class BugTrackLogbackInitializer implements GenericApplicationListener {
  private final @NotNull BugTrackProperties bugtrackingProperties;
  private final @NotNull List<String> loggers;
  @Nullable private BugTrackAppender bugtrackingAppender;

  public BugTrackLogbackInitializer(final @NotNull BugTrackProperties bugtrackingProperties) {
    this.bugtrackingProperties = Objects.requireNonNull(bugtrackingProperties, "properties are required");
    loggers = bugtrackingProperties.getLogging().getLoggers();
  }

  @Override
  public boolean supportsEventType(final @NotNull ResolvableType eventType) {
    return eventType.getRawClass() != null
        && ContextRefreshedEvent.class.isAssignableFrom(eventType.getRawClass());
  }

  @Override
  public void onApplicationEvent(final @NotNull ApplicationEvent event) {
    this.loggers.forEach(loggerName -> {
      final Logger logger = (Logger) LoggerFactory.getLogger(loggerName);
      if (!isBugTrackAppenderRegistered(logger)) {
        final BugTrackAppender bugtrackingAppender = getBugTrackAppender();

        Optional.ofNullable(bugtrackingProperties.getLogging().getMinimumBreadcrumbLevel())
            .map(slf4jLevel -> Level.toLevel(slf4jLevel.name()))
            .ifPresent(bugtrackingAppender::setMinimumBreadcrumbLevel);
        Optional.ofNullable(bugtrackingProperties.getLogging().getMinimumEventLevel())
            .map(slf4jLevel -> Level.toLevel(slf4jLevel.name()))
            .ifPresent(bugtrackingAppender::setMinimumEventLevel);
        Optional.ofNullable(bugtrackingProperties.getLogging().getMinimumLevel())
            .map(slf4jLevel -> Level.toLevel(slf4jLevel.name()))
            .ifPresent(bugtrackingAppender::setMinimumLevel);

        bugtrackingAppender.start();
        logger.addAppender(bugtrackingAppender);
      }
    });
  }

  @NotNull
  private BugTrackAppender getBugTrackAppender() {
    if (bugtrackingAppender == null) {
      bugtrackingAppender = new BugTrackAppender();
      bugtrackingAppender.setName("BUGTRACK_APPENDER");
      bugtrackingAppender.setContext((LoggerContext) LoggerFactory.getILoggerFactory());
    }
    return bugtrackingAppender;
  }

  private boolean isBugTrackAppenderRegistered(final @NotNull Logger logger) {
    final Iterator<Appender<ILoggingEvent>> it = logger.iteratorForAppenders();
    while (it.hasNext()) {
      final Appender<ILoggingEvent> appender = it.next();

      if (appender.getClass().equals(BugTrackAppender.class)) {
        return true;
      }
    }
    return false;
  }
}
