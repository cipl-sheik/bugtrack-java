package com.ciplnew.bugtracking.log4j2;

import static com.ciplnew.bugtracking.TypeCheckHint.LOG4J_LOG_EVENT;
import static com.ciplnew.bugtracking.TypeCheckHint.BUGTRACK_SYNTHETIC_EXCEPTION;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.DateUtils;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ITransportFactory;
import com.ciplnew.bugtracking.InitPriority;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackAttribute;
import com.ciplnew.bugtracking.BugTrackAttributes;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLogLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.exception.ExceptionMechanismException;
import com.ciplnew.bugtracking.logger.BugTrackLogParameters;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.protocol.Message;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.util.CollectionUtils;
import com.ciplnew.bugtracking.util.LoggerPropertiesUtil;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.plugins.Plugin;
import org.apache.logging.log4j.core.config.plugins.PluginAttribute;
import org.apache.logging.log4j.core.config.plugins.PluginElement;
import org.apache.logging.log4j.core.config.plugins.PluginFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Appender for Log4j2 in charge of sending the logged events to a BugTrack server. */
@Plugin(name = "BugTrack", category = "Core", elementType = "appender", printObject = true)
@Open
public class BugTrackAppender extends AbstractAppender {
  public static final String MECHANISM_TYPE = "Log4j2BugTrackAppender";

  private final @Nullable String dsn;
  private final @Nullable ITransportFactory transportFactory;
  private @NotNull Level minimumBreadcrumbLevel = Level.INFO;
  private @NotNull Level minimumEventLevel = Level.ERROR;
  private @NotNull Level minimumLevel = Level.INFO;
  private final @Nullable Boolean debug;
  private final @NotNull IScopes scopes;
  private final @Nullable List<String> contextTags;

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-log4j2", BuildConfig.VERSION_NAME);
  }

  /**
   * @deprecated This constructor is deprecated. Please use {@link #BugTrackAppender(String, Filter,
   *     String, Level, Level, Level, Boolean, ITransportFactory, IScopes, String[])} instead.
   */
  @Deprecated
  @SuppressWarnings("InlineMeSuggester")
  public BugTrackAppender(
      final @NotNull String name,
      final @Nullable Filter filter,
      final @Nullable String dsn,
      final @Nullable Level minimumBreadcrumbLevel,
      final @Nullable Level minimumEventLevel,
      final @Nullable Boolean debug,
      final @Nullable ITransportFactory transportFactory,
      final @NotNull IScopes scopes,
      final @Nullable String[] contextTags) {
    this(
        name,
        filter,
        dsn,
        minimumBreadcrumbLevel,
        minimumEventLevel,
        null,
        debug,
        transportFactory,
        scopes,
        contextTags);
  }

  public BugTrackAppender(
      final @NotNull String name,
      final @Nullable Filter filter,
      final @Nullable String dsn,
      final @Nullable Level minimumBreadcrumbLevel,
      final @Nullable Level minimumEventLevel,
      final @Nullable Level minimumLevel,
      final @Nullable Boolean debug,
      final @Nullable ITransportFactory transportFactory,
      final @NotNull IScopes scopes,
      final @Nullable String[] contextTags) {
    super(name, filter, null, true, null);
    this.dsn = dsn;
    if (minimumBreadcrumbLevel != null) {
      this.minimumBreadcrumbLevel = minimumBreadcrumbLevel;
    }
    if (minimumEventLevel != null) {
      this.minimumEventLevel = minimumEventLevel;
    }
    if (minimumLevel != null) {
      this.minimumLevel = minimumLevel;
    }
    this.debug = debug;
    this.transportFactory = transportFactory;
    this.scopes = scopes;
    this.contextTags = contextTags != null ? Arrays.asList(contextTags) : null;
  }

  /**
   * Create a BugTrack Appender.
   *
   * @param name The name of the Appender.
   * @param minimumBreadcrumbLevel The min. level of the breadcrumb.
   * @param minimumEventLevel The min. level of the event.
   * @param minimumLevel The min. level of the log event.
   * @param dsn the BugTrack DSN.
   * @param debug if BugTrack debug mode should be on
   * @param filter The filter, if any, to use.
   * @return The BugTrackAppender.
   */
  @PluginFactory
  public static @Nullable BugTrackAppender createAppender(
      @Nullable @PluginAttribute("name") final String name,
      @Nullable @PluginAttribute("minimumBreadcrumbLevel") final Level minimumBreadcrumbLevel,
      @Nullable @PluginAttribute("minimumEventLevel") final Level minimumEventLevel,
      @Nullable @PluginAttribute("minimumLevel") final Level minimumLevel,
      @Nullable @PluginAttribute("dsn") final String dsn,
      @Nullable @PluginAttribute("debug") final Boolean debug,
      @Nullable @PluginElement("filter") final Filter filter,
      @Nullable @PluginAttribute("contextTags") final String contextTags) {

    if (name == null) {
      LOGGER.error("No name provided for BugTrackAppender");
      return null;
    }
    return new BugTrackAppender(
        name,
        filter,
        dsn,
        minimumBreadcrumbLevel,
        minimumEventLevel,
        minimumLevel,
        debug,
        null,
        ScopesAdapter.getInstance(),
        contextTags != null ? contextTags.split(",") : null);
  }

  @Override
  public void start() {
    start(getOptionsConfiguration(null));
  }

  public @NotNull Level getMinimumBreadcrumbLevel() {
    return minimumBreadcrumbLevel;
  }

  public @NotNull Level getMinimumEventLevel() {
    return minimumEventLevel;
  }

  public @NotNull Level getMinimumLevel() {
    return minimumLevel;
  }

  @NotNull
  BugTrack.OptionsConfiguration<BugTrackOptions> getOptionsConfiguration(
      final @Nullable BugTrack.OptionsConfiguration<BugTrackOptions> additionalOptionsConfiguration) {
    return options -> {
      options.setEnableExternalConfiguration(true);
      options.setInitPriority(InitPriority.LOWEST);
      options.setDsn(dsn);
      if (debug != null) {
        options.setDebug(debug);
      }
      options.setBugTrackClientName(
          BuildConfig.BUGTRACK_LOG4J2_SDK_NAME + "/" + BuildConfig.VERSION_NAME);
      options.setSdkVersion(createSdkVersion(options));
      if (contextTags != null) {
        for (final String contextTag : contextTags) {
          options.addContextTag(contextTag);
        }
      }
      Optional.ofNullable(transportFactory).ifPresent(options::setTransportFactory);
      if (additionalOptionsConfiguration != null) {
        additionalOptionsConfiguration.configure(options);
      }
    };
  }

  void start(final @NotNull BugTrack.OptionsConfiguration<BugTrackOptions> optionsConfiguration) {
    try {
      BugTrack.init(optionsConfiguration);
    } catch (IllegalArgumentException e) {
      final @Nullable String errorMessage = e.getMessage();
      if (errorMessage == null || !errorMessage.startsWith("DSN is required.")) {
        LOGGER.warn("Failed to init BugTrack during appender initialization: " + errorMessage);
      }
    }
    addPackageAndIntegrationInfo();
    super.start();
  }

  @Override
  public void append(final @NotNull LogEvent eventObject) {
    if (scopes.getOptions().getLogs().isEnabled()
        && eventObject.getLevel().isMoreSpecificThan(minimumLevel)) {
      captureLog(eventObject);
    }
    if (eventObject.getLevel().isMoreSpecificThan(minimumEventLevel)) {
      final Hint hint = new Hint();
      hint.set(BUGTRACK_SYNTHETIC_EXCEPTION, eventObject);

      scopes.captureEvent(createEvent(eventObject), hint);
    }
    if (eventObject.getLevel().isMoreSpecificThan(minimumBreadcrumbLevel)) {
      final Hint hint = new Hint();
      hint.set(LOG4J_LOG_EVENT, eventObject);

      scopes.addBreadcrumb(createBreadcrumb(eventObject), hint);
    }
  }

  /**
   * Captures a BugTrack log from Log4j2's {@link LogEvent}.
   *
   * @param loggingEvent the log4j2 event
   */
  // for the Android compatibility we must use old Java Date class
  // Message.getFormat() is deprecated since log4j 2.24.0 without a replacement for reading the
  // message template
  @SuppressWarnings({"JdkObsolete", "deprecation"})
  protected void captureLog(@NotNull LogEvent loggingEvent) {
    final @NotNull BugTrackLogLevel bugtrackingLevel = toBugTrackLogLevel(loggingEvent.getLevel());

    final @Nullable Object[] arguments = loggingEvent.getMessage().getParameters();
    final @NotNull BugTrackAttributes attributes = BugTrackAttributes.of();

    final @Nullable String nonFormattedMessage = loggingEvent.getMessage().getFormat();
    final @NotNull String formattedMessage = loggingEvent.getMessage().getFormattedMessage();

    if (nonFormattedMessage != null && !formattedMessage.equals(nonFormattedMessage)) {
      attributes.add(
          BugTrackAttribute.stringAttribute("bugtracking.message.template", nonFormattedMessage));
    }

    final @NotNull Map<String, String> contextData = loggingEvent.getContextData().toMap();
    final @NotNull List<String> contextTags = scopes.getOptions().getContextTags();
    LoggerPropertiesUtil.applyPropertiesToAttributes(attributes, contextTags, contextData);

    final @NotNull BugTrackLogParameters params = BugTrackLogParameters.create(attributes);
    params.setOrigin("auto.log.log4j2");
    params.setMessageAlreadyFormatted(true);

    scopes.logger().log(bugtrackingLevel, params, formattedMessage, arguments);
  }

  /**
   * Creates {@link BugTrackEvent} from Log4j2 {@link LogEvent}.
   *
   * @param loggingEvent the log4j2 event
   * @return the bugtracking event
   */
  // for the Android compatibility we must use old Java Date class
  // Message.getFormat() is deprecated since log4j 2.24.0 without a replacement for reading the
  // message template
  @SuppressWarnings({"JdkObsolete", "deprecation"})
  protected @NotNull BugTrackEvent createEvent(final @NotNull LogEvent loggingEvent) {
    final BugTrackEvent event = new BugTrackEvent(DateUtils.getDateTime(loggingEvent.getTimeMillis()));
    final Message message = new Message();
    message.setMessage(loggingEvent.getMessage().getFormat());
    message.setFormatted(loggingEvent.getMessage().getFormattedMessage());
    message.setParams(toParams(loggingEvent.getMessage().getParameters()));
    event.setMessage(message);
    event.setLogger(loggingEvent.getLoggerName());
    event.setLevel(formatLevel(loggingEvent.getLevel()));

    final @Nullable Throwable thrown = loggingEvent.getThrown();
    if (thrown != null) {
      final Mechanism mechanism = new Mechanism();
      mechanism.setType(MECHANISM_TYPE);
      final Throwable mechanismException =
          new ExceptionMechanismException(mechanism, thrown, Thread.currentThread());
      event.setThrowable(mechanismException);
    }

    if (loggingEvent.getThreadName() != null) {
      event.setExtra("thread_name", loggingEvent.getThreadName());
    }

    if (loggingEvent.getMarker() != null) {
      event.setExtra("marker", loggingEvent.getMarker().toString());
    }

    final Map<String, String> contextData =
        CollectionUtils.filterMapEntries(
            loggingEvent.getContextData().toMap(), entry -> entry.getValue() != null);
    if (!contextData.isEmpty()) {
      // get tags from ScopesAdapter options to allow getting the correct tags if BugTrack has been
      // initialized somewhere else
      final List<String> contextTags = scopes.getOptions().getContextTags();
      LoggerPropertiesUtil.applyPropertiesToEvent(event, contextTags, contextData, "Context Data");
    }

    return event;
  }

  private @NotNull List<String> toParams(final @Nullable Object[] arguments) {
    if (arguments != null) {
      return Arrays.stream(arguments)
          .filter(Objects::nonNull)
          .map(Object::toString)
          .collect(Collectors.toList());
    } else {
      return Collections.emptyList();
    }
  }

  /**
   * Creates {@link Breadcrumb} from log4j2 {@link LogEvent}.
   *
   * @param loggingEvent the log4j2 event
   * @return the bugtracking breadcrumb
   */
  protected @NotNull Breadcrumb createBreadcrumb(final @NotNull LogEvent loggingEvent) {
    final Breadcrumb breadcrumb = new Breadcrumb();
    breadcrumb.setLevel(formatLevel(loggingEvent.getLevel()));
    breadcrumb.setCategory(loggingEvent.getLoggerName());
    breadcrumb.setMessage(loggingEvent.getMessage().getFormattedMessage());
    return breadcrumb;
  }

  /**
   * Transforms a {@link Level} into an {@link BugTrackLevel}.
   *
   * @param level original level as defined in log4j.
   * @return log level used within bugtracking.
   */
  private static @NotNull BugTrackLevel formatLevel(final @NotNull Level level) {
    if (level.isMoreSpecificThan(Level.FATAL)) {
      return BugTrackLevel.FATAL;
    } else if (level.isMoreSpecificThan(Level.ERROR)) {
      return BugTrackLevel.ERROR;
    } else if (level.isMoreSpecificThan(Level.WARN)) {
      return BugTrackLevel.WARNING;
    } else if (level.isMoreSpecificThan(Level.INFO)) {
      return BugTrackLevel.INFO;
    } else {
      return BugTrackLevel.DEBUG;
    }
  }

  /**
   * Transforms a {@link Level} into an {@link BugTrackLogLevel}.
   *
   * @param level original level as defined in log4j.
   * @return log level used within bugtracking.
   */
  private static @NotNull BugTrackLogLevel toBugTrackLogLevel(final @NotNull Level level) {
    if (level.isMoreSpecificThan(Level.FATAL)) {
      return BugTrackLogLevel.FATAL;
    } else if (level.isMoreSpecificThan(Level.ERROR)) {
      return BugTrackLogLevel.ERROR;
    } else if (level.isMoreSpecificThan(Level.WARN)) {
      return BugTrackLogLevel.WARN;
    } else if (level.isMoreSpecificThan(Level.INFO)) {
      return BugTrackLogLevel.INFO;
    } else if (level.isMoreSpecificThan(Level.DEBUG)) {
      return BugTrackLogLevel.DEBUG;
    } else {
      return BugTrackLogLevel.TRACE;
    }
  }

  private @NotNull SdkVersion createSdkVersion(final @NotNull BugTrackOptions bugtrackingOptions) {
    SdkVersion sdkVersion = bugtrackingOptions.getSdkVersion();

    final String name = BuildConfig.BUGTRACK_LOG4J2_SDK_NAME;
    final String version = BuildConfig.VERSION_NAME;
    sdkVersion = SdkVersion.updateSdkVersion(sdkVersion, name, version);

    return sdkVersion;
  }

  private void addPackageAndIntegrationInfo() {
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("Log4j");
  }
}
