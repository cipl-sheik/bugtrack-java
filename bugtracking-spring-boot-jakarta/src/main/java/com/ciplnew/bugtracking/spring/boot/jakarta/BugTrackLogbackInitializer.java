package com.ciplnew.bugtracking.spring.boot.jakarta;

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
  private final @NotNull BugTrackProperties bugtrackProperties;
  private final @NotNull List<String> loggers;
  @Nullable private BugTrackAppender bugtrackAppender;

  public BugTrackLogbackInitializer(final @NotNull BugTrackProperties bugtrackProperties) {
    this.bugtrackProperties = Objects.requireNonNull(bugtrackProperties, "properties are required");
    loggers = bugtrackProperties.getLogging().getLoggers();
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
        final BugTrackAppender bugtrackAppender = getBugTrackAppender();

        Optional.ofNullable(bugtrackProperties.getLogging().getMinimumBreadcrumbLevel())
            .map(slf4jLevel -> Level.toLevel(slf4jLevel.name()))
            .ifPresent(bugtrackAppender::setMinimumBreadcrumbLevel);
        Optional.ofNullable(bugtrackProperties.getLogging().getMinimumEventLevel())
            .map(slf4jLevel -> Level.toLevel(slf4jLevel.name()))
            .ifPresent(bugtrackAppender::setMinimumEventLevel);
        Optional.ofNullable(bugtrackProperties.getLogging().getMinimumLevel())
            .map(slf4jLevel -> Level.toLevel(slf4jLevel.name()))
            .ifPresent(bugtrackAppender::setMinimumLevel);

        bugtrackAppender.start();
        logger.addAppender(bugtrackAppender);
      }
    });
  }

  @NotNull
  private BugTrackAppender getBugTrackAppender() {
    if (bugtrackAppender == null) {
      bugtrackAppender = new BugTrackAppender();
      bugtrackAppender.setName("BUGTRACK_APPENDER");
      bugtrackAppender.setContext((LoggerContext) LoggerFactory.getILoggerFactory());
    }
    return bugtrackAppender;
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
