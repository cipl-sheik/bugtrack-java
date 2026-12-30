package com.ciplnew.bugtracking.spring.boot4;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.log4j2.BugTrackAppender;
import com.ciplnew.bugtracking.util.Objects;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.GenericApplicationListener;
import org.springframework.core.ResolvableType;

/** Registers {@link BugTrackAppender} after Spring context gets refreshed. */
@Open
public class BugTrackLog4j2Initializer implements GenericApplicationListener {
  private static final Logger logger = LoggerFactory.getLogger(BugTrackLog4j2Initializer.class);
  private static final String BUGTRACK_APPENDER_NAME = "BUGTRACK_APPENDER";

  private final @NotNull BugTrackProperties bugtrackingProperties;
  private final @NotNull List<String> loggers;
  @Nullable private BugTrackAppender bugtrackingAppender;

  public BugTrackLog4j2Initializer(final @NotNull BugTrackProperties bugtrackingProperties) {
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
    final Object context = LogManager.getContext(false);
    if (!(context instanceof LoggerContext loggerContext)) {
      logger.info(
          "BugTrack Log4j2 appender was not configured because Log4j2 Core is not the active logging backend. Log4j2 API calls may be routed through SLF4J.");
      return;
    }

    final Configuration configuration = loggerContext.getConfiguration();

    boolean changed = false;
    for (final String loggerName : normalizeLoggerNames(loggers)) {
      final LoggerConfig loggerConfig = getOrCreateLoggerConfig(configuration, loggerName);
      if (!isBugTrackAppenderRegistered(loggerConfig)) {
        loggerConfig.addAppender(getBugTrackAppender(configuration), null, null);
        changed = true;
      }
    }

    if (changed) {
      loggerContext.updateLoggers(configuration);
    }
  }

  private @NotNull LoggerConfig getOrCreateLoggerConfig(
      final @NotNull Configuration configuration, final @NotNull String loggerName) {
    if (LogManager.ROOT_LOGGER_NAME.equals(loggerName)) {
      return configuration.getRootLogger();
    }

    final LoggerConfig loggerConfig = configuration.getLoggerConfig(loggerName);
    if (loggerName.equals(loggerConfig.getName())) {
      return loggerConfig;
    }

    final LoggerConfig newLoggerConfig = new LoggerConfig(loggerName, null, true);
    newLoggerConfig.setParent(loggerConfig);
    configuration.addLogger(loggerName, newLoggerConfig);
    return newLoggerConfig;
  }

  private @NotNull BugTrackAppender getBugTrackAppender(final @NotNull Configuration configuration) {
    if (bugtrackingAppender == null) {
      bugtrackingAppender =
          new BugTrackAppender(
              BUGTRACK_APPENDER_NAME,
              null,
              null,
              toLog4jLevel(bugtrackingProperties.getLogging().getMinimumBreadcrumbLevel()),
              toLog4jLevel(bugtrackingProperties.getLogging().getMinimumEventLevel()),
              toLog4jLevel(bugtrackingProperties.getLogging().getMinimumLevel()),
              null,
              null,
              ScopesAdapter.getInstance(),
              null);
      bugtrackingAppender.start();
      configuration.addAppender(bugtrackingAppender);
    }
    return bugtrackingAppender;
  }

  private @NotNull Set<String> normalizeLoggerNames(final @NotNull List<String> loggerNames) {
    final Set<String> normalized = new LinkedHashSet<>();
    for (final String loggerName : loggerNames) {
      if (loggerName == null || loggerName.trim().isEmpty()) {
        continue;
      }
      normalized.add(normalizeLoggerName(loggerName.trim()));
    }
    return normalized;
  }

  private boolean isBugTrackAppenderRegistered(final @NotNull LoggerConfig loggerConfig) {
    return loggerConfig.getAppenders().values().stream()
        .anyMatch(appender -> appender.getClass().equals(BugTrackAppender.class));
  }

  private @NotNull String normalizeLoggerName(final @NotNull String loggerName) {
    if (org.slf4j.Logger.ROOT_LOGGER_NAME.equals(loggerName)) {
      return LogManager.ROOT_LOGGER_NAME;
    }
    return loggerName;
  }

  private @Nullable Level toLog4jLevel(final @Nullable org.slf4j.event.Level slf4jLevel) {
    return slf4jLevel == null ? null : Level.getLevel(slf4jLevel.name());
  }
}
