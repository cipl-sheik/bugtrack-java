package com.ciplnew.bugtracking.appradar;

import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.protocol.Message;
import com.ciplnew.bugtracking.protocol.Request;
import com.ciplnew.bugtracking.protocol.Response;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.protocol.BugTrackException;
import com.ciplnew.bugtracking.protocol.BugTrackRuntime;
import com.ciplnew.bugtracking.protocol.BugTrackStackFrame;
import com.ciplnew.bugtracking.protocol.BugTrackStackTrace;
import com.ciplnew.bugtracking.protocol.User;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Converts a captured error event into AppRadar ingest JSON. */
public final class AppRadarEventConverter {
  static final int MAX_MESSAGE = 2000;
  static final int MAX_FRAMES = 128;
  static final int MAX_CONTEXT_LINES = 32;
  static final int MAX_BREADCRUMBS = 100;
  static final int MAX_TAGS = 64;
  static final int MAX_BODY_BYTES = 2 * 1024 * 1024;

  private AppRadarEventConverter() {}

  public static @NotNull String toJson(final @NotNull BugTrackEvent event) {
    return AppRadarJson.stringify(toPayload(event));
  }

  public static @NotNull Map<String, Object> toPayload(final @NotNull BugTrackEvent event) {
    final BugTrackException last = lastException(event);
    final List<Map<String, Object>> frames = frames(last);
    final Map<String, Object> exception = new LinkedHashMap<>();
    String type = last != null ? last.getType() : null;
    String message = last != null ? last.getValue() : null;
    if (isBlank(type)) {
      type = "Message";
    }
    if (isBlank(message)) {
      message = messageText(event);
    }
    if (isBlank(message)) {
      message = type;
    }
    final String safeType = type == null ? "Message" : type;
    final String safeMessage = message == null ? safeType : message;
    exception.put("type", safeType);
    exception.put("message", truncate(safeMessage, MAX_MESSAGE));
    if (!frames.isEmpty()) {
      final Map<String, Object> top = frames.get(0);
      putIfPresent(exception, "file", top.get("filename"));
      putIfPresent(exception, "line", top.get("lineno"));
      putIfPresent(exception, "function", top.get("function"));
    }

    final Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("event_id", eventId(event));
    payload.put("level", level(event.getLevel()));
    putIfPresent(payload, "environment", event.getEnvironment());
    payload.put("platform", platform(event));
    putIfPresent(payload, "framework", framework(event));
    putIfPresent(payload, "release", event.getRelease());
    putIfPresent(payload, "culprit", firstNonBlank(event.getTransaction(), culprit(frames)));
    payload.put(
        "timestamp",
        event.getTimestamp() != null ? event.getTimestamp().toInstant().toString() : Instant.now().toString());
    putIfPresent(payload, "transaction", event.getTransaction());
    putIfPresent(payload, "server_name", event.getServerName());
    payload.put("exception", exception);
    if (!frames.isEmpty()) {
      payload.put("stacktrace", frames);
    }
    final List<Map<String, Object>> breadcrumbs = breadcrumbs(event.getBreadcrumbs());
    if (!breadcrumbs.isEmpty()) {
      payload.put("breadcrumbs", breadcrumbs);
    }
    final Map<String, Object> request = request(event.getRequest());
    if (request != null) {
      payload.put("request", request);
    }
    final Map<String, Object> response = response(event);
    if (response != null) {
      payload.put("response", response);
    }
    final Map<String, Object> user = user(event.getUser());
    if (user != null) {
      payload.put("user", user);
    }
    final Map<String, Object> runtime = runtime(event);
    if (runtime != null) {
      payload.put("runtime", runtime);
    }
    final Map<String, String> tags = tags(event.getTags());
    if (tags != null) {
      payload.put("tags", tags);
    }
    if (event.getExtras() != null && !event.getExtras().isEmpty()) {
      payload.put("extra", event.getExtras());
    }
    payload.put("sdk", sdk(event.getSdk()));
    return fitBody(payload);
  }

  private static @Nullable BugTrackException lastException(final BugTrackEvent event) {
    final List<BugTrackException> values = event.getExceptions();
    if (values == null || values.isEmpty()) {
      return null;
    }
    return values.get(values.size() - 1);
  }

  private static List<Map<String, Object>> frames(final @Nullable BugTrackException exception) {
    if (exception == null || exception.getStacktrace() == null) {
      return new ArrayList<>();
    }
    final BugTrackStackTrace stacktrace = exception.getStacktrace();
    final List<BugTrackStackFrame> raw = stacktrace.getFrames();
    if (raw == null || raw.isEmpty()) {
      return new ArrayList<>();
    }
    final int start = Math.max(0, raw.size() - MAX_FRAMES);
    final List<Map<String, Object>> frames = new ArrayList<>();
    for (int i = raw.size() - 1; i >= start; i--) {
      frames.add(frame(raw.get(i)));
    }
    return frames;
  }

  private static Map<String, Object> frame(final BugTrackStackFrame source) {
    final Map<String, Object> frame = new LinkedHashMap<>();
    putIfPresent(frame, "filename", source.getFilename());
    putIfPresent(frame, "abs_path", source.getAbsPath());
    putIfPresent(frame, "function", source.getFunction());
    putIfPresent(frame, "module", source.getModule());
    putIfPresent(frame, "lineno", source.getLineno());
    putIfPresent(frame, "colno", source.getColno());
    putIfPresent(frame, "context_line", source.getContextLine());
    putIfPresent(frame, "pre_context", trimContext(source.getPreContext(), true));
    putIfPresent(frame, "post_context", trimContext(source.getPostContext(), false));
    if (source.isInApp() != null) {
      frame.put("in_app", source.isInApp());
    }
    return frame;
  }

  private static @Nullable List<String> trimContext(
      final @Nullable List<String> lines, final boolean fromEnd) {
    if (lines == null || lines.isEmpty()) {
      return null;
    }
    if (lines.size() <= MAX_CONTEXT_LINES) {
      return lines;
    }
    if (fromEnd) {
      return lines.subList(lines.size() - MAX_CONTEXT_LINES, lines.size());
    }
    return lines.subList(0, MAX_CONTEXT_LINES);
  }

  private static List<Map<String, Object>> breadcrumbs(final @Nullable List<Breadcrumb> source) {
    if (source == null || source.isEmpty()) {
      return new ArrayList<>();
    }
    final int start = Math.max(0, source.size() - MAX_BREADCRUMBS);
    final List<Map<String, Object>> out = new ArrayList<>();
    for (int i = start; i < source.size(); i++) {
      final Breadcrumb crumb = source.get(i);
      final Map<String, Object> item = new LinkedHashMap<>();
      putIfPresent(item, "message", crumb.getMessage());
      putIfPresent(item, "type", crumb.getType());
      putIfPresent(item, "category", crumb.getCategory());
      if (crumb.getLevel() != null) {
        item.put("level", crumb.getLevel().name().toLowerCase(java.util.Locale.ROOT));
      }
      if (crumb.getData() != null && !crumb.getData().isEmpty()) {
        item.put("data", crumb.getData());
      }
      out.add(item);
    }
    return out;
  }

  private static @Nullable Map<String, Object> request(final @Nullable Request request) {
    if (request == null) {
      return null;
    }
    final Map<String, Object> out = new LinkedHashMap<>();
    putIfPresent(out, "url", request.getUrl());
    putIfPresent(out, "method", request.getMethod());
    putIfPresent(out, "query_string", request.getQueryString());
    putIfPresent(out, "headers", request.getHeaders());
    return out.isEmpty() ? null : out;
  }

  private static @Nullable Map<String, Object> response(final BugTrackEvent event) {
    Integer status = null;
    final Response contextResponse = event.getContexts().getResponse();
    if (contextResponse != null) {
      status = contextResponse.getStatusCode();
    }
    if (status == null && event.getTags() != null) {
      status = parseStatus(event.getTags().get("http.status_code"));
      if (status == null) {
        status = parseStatus(event.getTags().get("status_code"));
      }
    }
    if (status == null && event.getRequest() != null) {
      status = 500;
    }
    if (status == null) {
      return null;
    }
    final Map<String, Object> out = new LinkedHashMap<>();
    out.put("status", status);
    return out;
  }

  private static @Nullable Map<String, Object> user(final @Nullable User user) {
    if (user == null) {
      return null;
    }
    final Map<String, Object> out = new LinkedHashMap<>();
    putIfPresent(out, "id", user.getId());
    putIfPresent(out, "email", user.getEmail());
    putIfPresent(out, "username", user.getUsername());
    putIfPresent(out, "ip_address", user.getIpAddress());
    return out.isEmpty() ? null : out;
  }

  private static @Nullable Map<String, Object> runtime(final BugTrackEvent event) {
    final Map<String, Object> out = new LinkedHashMap<>();
    final BugTrackRuntime runtime = event.getContexts().getRuntime();
    if (runtime != null) {
      putIfPresent(out, "name", runtime.getName());
      putIfPresent(out, "version", runtime.getVersion());
    }
    if (event.getContexts().getOperatingSystem() != null) {
      putIfPresent(out, "os_name", event.getContexts().getOperatingSystem().getName());
      putIfPresent(out, "os_version", event.getContexts().getOperatingSystem().getVersion());
    }
    putIfPresent(out, "java_version", System.getProperty("java.version"));
    return out.isEmpty() ? null : out;
  }

  private static @Nullable Map<String, String> tags(final @Nullable Map<String, String> tags) {
    if (tags == null || tags.isEmpty()) {
      return null;
    }
    final Map<String, String> out = new LinkedHashMap<>();
    int count = 0;
    for (final Map.Entry<String, String> entry : tags.entrySet()) {
      if (count >= MAX_TAGS) {
        break;
      }
      if (entry.getKey() != null && entry.getValue() != null) {
        out.put(entry.getKey(), entry.getValue());
        count++;
      }
    }
    return out.isEmpty() ? null : out;
  }

  private static Map<String, Object> sdk(final @Nullable SdkVersion sdk) {
    final Map<String, Object> out = new LinkedHashMap<>();
    out.put("name", AppRadarConfig.getSdkName());
    out.put("version", sdk != null && sdk.getVersion() != null ? sdk.getVersion() : AppRadarConfig.SDK_VERSION);
    return out;
  }

  private static String eventId(final BugTrackEvent event) {
    if (event.getEventId() != null) {
      final String raw = event.getEventId().toString().replace("-", "");
      if (raw.length() == 32) {
        return raw.substring(0, 8)
            + "-"
            + raw.substring(8, 12)
            + "-"
            + raw.substring(12, 16)
            + "-"
            + raw.substring(16, 20)
            + "-"
            + raw.substring(20);
      }
      try {
        return UUID.fromString(event.getEventId().toString()).toString();
      } catch (final IllegalArgumentException ignored) {
        // fall through
      }
    }
    return UUID.randomUUID().toString();
  }

  private static String platform(final BugTrackEvent event) {
    if (event.getPlatform() != null && !event.getPlatform().isEmpty()) {
      if ("java".equalsIgnoreCase(event.getPlatform())
          || event.getPlatform().toLowerCase(java.util.Locale.ROOT).contains("android")) {
        return "java";
      }
    }
    return "java";
  }

  private static @Nullable String framework(final BugTrackEvent event) {
    if (AppRadarConfig.SDK_NAME_SPRING.equals(AppRadarConfig.getSdkName())) {
      return "spring-boot";
    }
    if (AppRadarConfig.SDK_NAME_ANDROID.equals(AppRadarConfig.getSdkName())
        || (event.getPlatform() != null
            && event.getPlatform().toLowerCase(java.util.Locale.ROOT).contains("android"))) {
      return "android";
    }
    return null;
  }

  private static @Nullable String messageText(final BugTrackEvent event) {
    final Message message = event.getMessage();
    if (message == null) {
      return null;
    }
    if (!isBlank(message.getFormatted())) {
      return message.getFormatted();
    }
    return message.getMessage();
  }

  private static String level(final @Nullable BugTrackLevel level) {
    if (level == null) {
      return "error";
    }
    switch (level) {
      case FATAL:
        return "fatal";
      case WARNING:
        return "warning";
      case INFO:
        return "info";
      case DEBUG:
        return "debug";
      default:
        return "error";
    }
  }

  private static @Nullable String culprit(final List<Map<String, Object>> frames) {
    if (frames.isEmpty()) {
      return null;
    }
    final Object function = frames.get(0).get("function");
    return function == null ? null : String.valueOf(function);
  }

  private static Map<String, Object> fitBody(final Map<String, Object> payload) {
    String json = AppRadarJson.stringify(payload);
    if (json.getBytes(StandardCharsets.UTF_8).length <= MAX_BODY_BYTES) {
      return payload;
    }
    for (final String field : new String[] {"extra", "breadcrumbs", "request", "runtime", "user"}) {
      payload.remove(field);
      json = AppRadarJson.stringify(payload);
      if (json.getBytes(StandardCharsets.UTF_8).length <= MAX_BODY_BYTES) {
        return payload;
      }
    }
    return payload;
  }

  private static void putIfPresent(
      final Map<String, Object> target, final String key, final @Nullable Object value) {
    if (value == null) {
      return;
    }
    if (value instanceof String && ((String) value).isEmpty()) {
      return;
    }
    target.put(key, value);
  }

  private static @Nullable Integer parseStatus(final @Nullable String raw) {
    if (raw == null) {
      return null;
    }
    try {
      final int status = Integer.parseInt(raw);
      return status >= 100 && status <= 599 ? status : null;
    } catch (final NumberFormatException ignored) {
      return null;
    }
  }

  private static @NotNull String truncate(final @NotNull String value, final int limit) {
    if (value.length() <= limit) {
      return value;
    }
    return value.substring(0, Math.max(0, limit - 3)) + "...";
  }

  private static boolean isBlank(final @Nullable String value) {
    return value == null || value.trim().isEmpty();
  }

  private static @Nullable String firstNonBlank(final @Nullable String first, final @Nullable String second) {
    if (!isBlank(first)) {
      return first;
    }
    return isBlank(second) ? null : second;
  }
}
