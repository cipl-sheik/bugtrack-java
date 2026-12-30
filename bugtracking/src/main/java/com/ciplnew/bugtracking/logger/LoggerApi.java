package com.ciplnew.bugtracking.logger;

import com.ciplnew.bugtracking.IScope;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.PropagationContext;
import com.ciplnew.bugtracking.Scopes;
import com.ciplnew.bugtracking.BugTrackAttribute;
import com.ciplnew.bugtracking.BugTrackAttributeType;
import com.ciplnew.bugtracking.BugTrackAttributes;
import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLogEvent;
import com.ciplnew.bugtracking.BugTrackLogEventAttributeValue;
import com.ciplnew.bugtracking.BugTrackLogLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.SpanId;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.User;
import com.ciplnew.bugtracking.util.Platform;
import com.ciplnew.bugtracking.util.TracingUtils;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class LoggerApi implements ILoggerApi {

  private final @NotNull Scopes scopes;

  public LoggerApi(final @NotNull Scopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public void trace(final @Nullable String message, final @Nullable Object... args) {
    log(BugTrackLogLevel.TRACE, message, args);
  }

  @Override
  public void debug(final @Nullable String message, final @Nullable Object... args) {
    log(BugTrackLogLevel.DEBUG, message, args);
  }

  @Override
  public void info(final @Nullable String message, final @Nullable Object... args) {
    log(BugTrackLogLevel.INFO, message, args);
  }

  @Override
  public void warn(final @Nullable String message, final @Nullable Object... args) {
    log(BugTrackLogLevel.WARN, message, args);
  }

  @Override
  public void error(final @Nullable String message, final @Nullable Object... args) {
    log(BugTrackLogLevel.ERROR, message, args);
  }

  @Override
  public void fatal(final @Nullable String message, final @Nullable Object... args) {
    log(BugTrackLogLevel.FATAL, message, args);
  }

  @Override
  public void log(
      final @NotNull BugTrackLogLevel level,
      final @Nullable String message,
      final @Nullable Object... args) {
    captureLog(level, BugTrackLogParameters.create(null, null), message, args);
  }

  @Override
  public void log(
      final @NotNull BugTrackLogLevel level,
      final @Nullable BugTrackDate timestamp,
      final @Nullable String message,
      final @Nullable Object... args) {
    captureLog(level, BugTrackLogParameters.create(timestamp, null), message, args);
  }

  @Override
  public void log(
      final @NotNull BugTrackLogLevel level,
      final @NotNull BugTrackLogParameters params,
      final @Nullable String message,
      final @Nullable Object... args) {
    captureLog(level, params, message, args);
  }

  @SuppressWarnings("AnnotateFormatMethod")
  private void captureLog(
      final @NotNull BugTrackLogLevel level,
      final @NotNull BugTrackLogParameters params,
      final @Nullable String message,
      final @Nullable Object... args) {
    final @NotNull BugTrackOptions options = scopes.getOptions();
    try {
      if (!scopes.isEnabled()) {
        options
            .getLogger()
            .log(BugTrackLevel.WARNING, "Instance is disabled and this 'logger' call is a no-op.");
        return;
      }

      if (message == null) {
        return;
      }

      final @Nullable BugTrackDate timestamp = params.getTimestamp();
      final @NotNull BugTrackDate timestampToUse =
          timestamp == null ? options.getDateProvider().now() : timestamp;
      final @NotNull String messageToUse =
          params.isMessageAlreadyFormatted() ? message : maybeFormatMessage(message, args);

      final @NotNull IScope combinedScope = scopes.getCombinedScopeView();
      final @NotNull PropagationContext propagationContext = combinedScope.getPropagationContext();
      final @Nullable ISpan span = combinedScope.getSpan();
      if (span == null) {
        TracingUtils.maybeUpdateBaggage(combinedScope, options);
      }
      final @NotNull BugTrackId traceId =
          span == null ? propagationContext.getTraceId() : span.getSpanContext().getTraceId();
      final @NotNull SpanId spanId =
          span == null ? propagationContext.getSpanId() : span.getSpanContext().getSpanId();
      final BugTrackLogEvent logEvent =
          new BugTrackLogEvent(traceId, timestampToUse, messageToUse, level);
      logEvent.setSpanId(spanId);
      logEvent.setAttributes(createAttributes(params, message, args));
      logEvent.setSeverityNumber(level.getSeverityNumber());

      scopes.getClient().captureLog(logEvent, combinedScope);
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, "Error while capturing log event", e);
    }
  }

  private @NotNull String maybeFormatMessage(
      final @NotNull String message, final @Nullable Object[] args) {
    if (args == null || args.length == 0) {
      return message;
    }

    try {
      return String.format(message, args);
    } catch (Throwable t) {
      scopes
          .getOptions()
          .getLogger()
          .log(BugTrackLevel.ERROR, "Error while running log through String.format", t);
      return message;
    }
  }

  private @NotNull Map<String, BugTrackLogEventAttributeValue> createAttributes(
      final @NotNull BugTrackLogParameters params,
      final @NotNull String message,
      final @Nullable Object... args) {
    final @NotNull HashMap<String, BugTrackLogEventAttributeValue> attributes = new HashMap<>();

    final @NotNull Map<String, BugTrackAttribute> scopeAttributes =
        scopes.getCombinedScopeView().getAttributes();
    for (BugTrackAttribute scopeAttribute : scopeAttributes.values()) {
      attributes.put(
          scopeAttribute.getName(), BugTrackLogEventAttributeValue.fromAttribute(scopeAttribute));
    }

    final @NotNull String origin = params.getOrigin();
    if (!"manual".equalsIgnoreCase(origin)) {
      attributes.put(
          "bugtrack.origin", new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, origin));
    }

    final @Nullable BugTrackAttributes incomingAttributes = params.getAttributes();

    if (incomingAttributes != null) {
      for (BugTrackAttribute attribute : incomingAttributes.getAttributes().values()) {
        attributes.put(attribute.getName(), BugTrackLogEventAttributeValue.fromAttribute(attribute));
      }
    }

    if (args != null) {
      int i = 0;
      for (Object arg : args) {
        final @NotNull BugTrackAttributeType type = BugTrackAttributeType.inferFrom(arg);
        attributes.put(
            "bugtrack.message.parameter." + i, new BugTrackLogEventAttributeValue(type, arg));
        i++;
      }
      if (i > 0) {
        if (attributes.get("bugtrack.message.template") == null) {
          attributes.put(
              "bugtrack.message.template",
              new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, message));
        }
      }
    }

    final @Nullable SdkVersion sdkVersion = scopes.getOptions().getSdkVersion();
    if (sdkVersion != null) {
      attributes.put(
          "bugtrack.sdk.name",
          new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, sdkVersion.getName()));
      attributes.put(
          "bugtrack.sdk.version",
          new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, sdkVersion.getVersion()));
    }

    final @Nullable String scopeEnvironment = scopes.getCombinedScopeView().getEnvironment();
    final @Nullable String environment =
        scopeEnvironment != null ? scopeEnvironment : scopes.getOptions().getEnvironment();
    if (environment != null) {
      attributes.put(
          "bugtrack.environment",
          new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, environment));
    }

    final @NotNull BugTrackId scopeReplayId = scopes.getCombinedScopeView().getReplayId();
    if (!BugTrackId.EMPTY_ID.equals(scopeReplayId)) {
      attributes.put(
          "bugtrack.replay_id",
          new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, scopeReplayId.toString()));
    } else {
      final @NotNull BugTrackId controllerReplayId =
          scopes.getOptions().getReplayController().getReplayId();
      if (!BugTrackId.EMPTY_ID.equals(controllerReplayId)) {
        attributes.put(
            "bugtrack.replay_id",
            new BugTrackLogEventAttributeValue(
                BugTrackAttributeType.STRING, controllerReplayId.toString()));
        attributes.put(
            "bugtrack._internal.replay_is_buffering",
            new BugTrackLogEventAttributeValue(BugTrackAttributeType.BOOLEAN, true));
      }
    }

    final @Nullable String release = scopes.getOptions().getRelease();
    if (release != null) {
      attributes.put(
          "bugtrack.release", new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, release));
    }

    if (Platform.isJvm()) {
      setServerName(attributes);
    }

    setUser(attributes);

    return attributes;
  }

  private void setServerName(final @NotNull Map<String, BugTrackLogEventAttributeValue> attributes) {
    final @NotNull BugTrackOptions options = scopes.getOptions();
    final @Nullable String optionsServerName = options.getServerName();
    if (optionsServerName != null) {
      attributes.put(
          "server.address",
          new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, optionsServerName));
    } else if (options.isAttachServerName()) {
      final @Nullable String hostname = options.getHostnameCache().getHostname();
      if (hostname != null) {
        attributes.put(
            "server.address",
            new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, hostname));
      }
    }
  }

  private void setUser(final @NotNull Map<String, BugTrackLogEventAttributeValue> attributes) {
    final @Nullable User user = scopes.getCombinedScopeView().getUser();
    if (user == null) {
      // In case no user is set, we should fallback to the distinct id, known as installation id,
      // which is used on Android as default user id
      final @Nullable String id = scopes.getOptions().getDistinctId();
      if (id != null) {
        attributes.put("user.id", new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, id));
      }
    } else {
      final @Nullable String id = user.getId();
      if (id != null) {
        attributes.put("user.id", new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, id));
      }
      final @Nullable String username = user.getUsername();
      if (username != null) {
        attributes.put(
            "user.name", new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, username));
      }
      final @Nullable String email = user.getEmail();
      if (email != null) {
        attributes.put(
            "user.email", new BugTrackLogEventAttributeValue(BugTrackAttributeType.STRING, email));
      }
    }
  }
}
