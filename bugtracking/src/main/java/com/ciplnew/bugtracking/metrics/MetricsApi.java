package com.ciplnew.bugtracking.metrics;

import com.ciplnew.bugtracking.IScope;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.PropagationContext;
import com.ciplnew.bugtracking.Scopes;
import com.ciplnew.bugtracking.BugTrackAttribute;
import com.ciplnew.bugtracking.BugTrackAttributeType;
import com.ciplnew.bugtracking.BugTrackAttributes;
import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackLogEventAttributeValue;
import com.ciplnew.bugtracking.BugTrackMetricsEvent;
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

public final class MetricsApi implements IMetricsApi {

  private final @NotNull Scopes scopes;

  public MetricsApi(final @NotNull Scopes scopes) {
    this.scopes = scopes;
  }

  @Override
  public void count(final @NotNull String name) {
    captureMetrics(BugTrackMetricsParameters.create(null, null), name, "counter", 1.0, null);
  }

  @Override
  public void count(final @NotNull String name, final @Nullable Double value) {
    captureMetrics(BugTrackMetricsParameters.create(null, null), name, "counter", value, null);
  }

  @Override
  public void count(final @NotNull String name, final @Nullable String unit) {
    captureMetrics(BugTrackMetricsParameters.create(null, null), name, "counter", 1.0, unit);
  }

  @Override
  public void count(
      final @NotNull String name, final @Nullable Double value, final @Nullable String unit) {
    captureMetrics(BugTrackMetricsParameters.create(null, null), name, "counter", value, unit);
  }

  @Override
  public void count(
      final @NotNull String name,
      final @Nullable Double value,
      final @Nullable String unit,
      final @NotNull BugTrackMetricsParameters params) {
    captureMetrics(params, name, "counter", value, unit);
  }

  @Override
  public void distribution(final @NotNull String name, final @Nullable Double value) {
    captureMetrics(BugTrackMetricsParameters.create(null, null), name, "distribution", value, null);
  }

  @Override
  public void distribution(
      final @NotNull String name, final @Nullable Double value, final @Nullable String unit) {
    captureMetrics(BugTrackMetricsParameters.create(null, null), name, "distribution", value, unit);
  }

  @Override
  public void distribution(
      final @NotNull String name,
      final @Nullable Double value,
      final @Nullable String unit,
      final @NotNull BugTrackMetricsParameters params) {
    captureMetrics(params, name, "distribution", value, unit);
  }

  @Override
  public void gauge(final @NotNull String name, final @Nullable Double value) {
    captureMetrics(BugTrackMetricsParameters.create(null, null), name, "gauge", value, null);
  }

  @Override
  public void gauge(
      final @NotNull String name, final @Nullable Double value, final @Nullable String unit) {
    captureMetrics(BugTrackMetricsParameters.create(null, null), name, "gauge", value, unit);
  }

  @Override
  public void gauge(
      final @NotNull String name,
      final @Nullable Double value,
      final @Nullable String unit,
      final @NotNull BugTrackMetricsParameters params) {
    captureMetrics(params, name, "gauge", value, unit);
  }

  @SuppressWarnings("AnnotateFormatMethod")
  private void captureMetrics(
      final @NotNull BugTrackMetricsParameters params,
      final @Nullable String name,
      final @Nullable String type,
      final @Nullable Double value,
      final @Nullable String unit) {
    final @NotNull BugTrackOptions options = scopes.getOptions();
    try {
      if (!scopes.isEnabled()) {
        options
            .getLogger()
            .log(BugTrackLevel.WARNING, "Instance is disabled and this 'metrics' call is a no-op.");
        return;
      }

      if (name == null) {
        return;
      }

      if (type == null) {
        return;
      }

      if (value == null) {
        return;
      }

      final @Nullable BugTrackDate timestamp = params.getTimestamp();
      final @NotNull BugTrackDate timestampToUse =
          timestamp == null ? options.getDateProvider().now() : timestamp;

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
      final BugTrackMetricsEvent metricsEvent =
          new BugTrackMetricsEvent(traceId, timestampToUse, name, type, value);
      metricsEvent.setSpanId(spanId);
      metricsEvent.setUnit(unit);
      metricsEvent.setAttributes(createAttributes(params));

      scopes.getClient().captureMetric(metricsEvent, combinedScope, params.getHint());
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, "Error while capturing metrics event", e);
    }
  }

  private @NotNull Map<String, BugTrackLogEventAttributeValue> createAttributes(
      final @NotNull BugTrackMetricsParameters params) {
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
