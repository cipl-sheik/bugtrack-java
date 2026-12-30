package com.ciplnew.bugtracking.servlet.jakarta;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.protocol.Request;
import com.ciplnew.bugtracking.util.HttpUtils;
import com.ciplnew.bugtracking.util.Objects;
import com.ciplnew.bugtracking.util.UrlUtils;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Attaches information about HTTP request to {@link BugTrackEvent}. */
final class BugTrackRequestHttpServletRequestProcessor implements BugTrackEventProcessor {

  private final @NotNull HttpServletRequest httpRequest;
  private final @NotNull BugTrackOptions options;

  public BugTrackRequestHttpServletRequestProcessor(
      @NotNull HttpServletRequest httpRequest, @NotNull BugTrackOptions options) {
    this.httpRequest = Objects.requireNonNull(httpRequest, "httpRequest is required");
    this.options = Objects.requireNonNull(options, "options are required");
  }

  // httpRequest.getRequestURL() returns StringBuffer which is considered an obsolete class.
  @SuppressWarnings("JdkObsolete")
  @Override
  public @NotNull BugTrackEvent process(@NotNull BugTrackEvent event, @NotNull Hint hint) {
    final Request bugtrackRequest = new Request();
    bugtrackRequest.setMethod(httpRequest.getMethod());
    final @NotNull UrlUtils.UrlDetails urlDetails =
        UrlUtils.parse(httpRequest.getRequestURL().toString(), options.getDataCollectionResolver());
    urlDetails.applyToRequest(bugtrackRequest);
    bugtrackRequest.setQueryString(
        UrlUtils.filterQueryParams(
            httpRequest.getQueryString(), options.getDataCollectionResolver()));
    bugtrackRequest.setHeaders(resolveHeadersMap(httpRequest));

    event.setRequest(bugtrackRequest);
    return event;
  }

  private @NotNull Map<String, String> resolveHeadersMap(
      final @NotNull HttpServletRequest request) {
    final Map<String, String> headersMap = new HashMap<>();
    for (String headerName : Collections.list(request.getHeaderNames())) {
      if (options.getDataCollectionResolver().isDataCollectionConfigured()
          || !HttpUtils.containsSensitiveHeader(headerName.toUpperCase(Locale.ROOT))) {
        headersMap.put(headerName, toString(request.getHeaders(headerName)));
      }
    }
    if (options.getDataCollectionResolver().isDataCollectionConfigured()) {
      return HttpUtils.filterHeaders(
          headersMap, options.getDataCollectionResolver().getHttpRequestHeaders());
    }
    return headersMap;
  }

  private static @Nullable String toString(final @Nullable Enumeration<String> enumeration) {
    return enumeration != null ? String.join(",", Collections.list(enumeration)) : null;
  }

  @Override
  public @Nullable Long getOrder() {
    return 4000L;
  }
}
