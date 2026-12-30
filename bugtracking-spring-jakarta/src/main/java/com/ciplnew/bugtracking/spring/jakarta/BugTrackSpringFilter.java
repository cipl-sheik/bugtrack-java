package com.ciplnew.bugtracking.spring.jakarta;

import static com.ciplnew.bugtracking.BugTrackOptions.RequestSize.*;
import static com.ciplnew.bugtracking.TypeCheckHint.SPRING_REQUEST_FILTER_REQUEST;
import static com.ciplnew.bugtracking.TypeCheckHint.SPRING_REQUEST_FILTER_RESPONSE;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.BugTrackOptions.RequestSize;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.spring.jakarta.tracing.SpringMvcTransactionNameProvider;
import com.ciplnew.bugtracking.spring.jakarta.tracing.TransactionNameProvider;
import com.ciplnew.bugtracking.util.Objects;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.MediaType;
import org.springframework.util.InvalidMimeTypeException;
import org.springframework.util.MimeType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

@Open
public class BugTrackSpringFilter extends OncePerRequestFilter {
  public static final String REPORTED_ATTRIBUTE = "bugtrack.reported";

  private final @NotNull IScopes scopesBeforeForking;
  private final @NotNull BugTrackRequestResolver requestResolver;
  private final @NotNull TransactionNameProvider transactionNameProvider;

  public BugTrackSpringFilter(
      final @NotNull IScopes scopes,
      final @NotNull BugTrackRequestResolver requestResolver,
      final @NotNull TransactionNameProvider transactionNameProvider) {
    this.scopesBeforeForking = Objects.requireNonNull(scopes, "scopes are required");
    this.requestResolver = Objects.requireNonNull(requestResolver, "requestResolver is required");
    this.transactionNameProvider =
        Objects.requireNonNull(transactionNameProvider, "transactionNameProvider is required");
  }

  public BugTrackSpringFilter(final @NotNull IScopes scopes) {
    this(scopes, new BugTrackRequestResolver(scopes), new SpringMvcTransactionNameProvider());
  }

  public BugTrackSpringFilter() {
    this(ScopesAdapter.getInstance());
  }

  @Override
  protected void doFilterInternal(
      final @NotNull HttpServletRequest servletRequest,
      final @NotNull HttpServletResponse response,
      final @NotNull FilterChain filterChain)
      throws ServletException, IOException {
    if (scopesBeforeForking.isEnabled()) {
      // request may qualify for caching request body, if so resolve cached request
      final HttpServletRequest request =
          resolveHttpServletRequest(scopesBeforeForking, servletRequest);
      final @NotNull IScopes forkedScopes = scopesBeforeForking.forkedScopes("BugTrackSpringFilter");
      try (final @NotNull IBugTrackLifecycleToken ignored = forkedScopes.makeCurrent()) {
        final Hint hint = new Hint();
        hint.set(SPRING_REQUEST_FILTER_REQUEST, servletRequest);
        hint.set(SPRING_REQUEST_FILTER_RESPONSE, response);

        forkedScopes.addBreadcrumb(
            Breadcrumb.http(request.getRequestURI(), request.getMethod()), hint);
        configureScope(forkedScopes, request);
        filterChain.doFilter(request, response);
        reportStatusOnly(forkedScopes, request, response);
      }
    } else {
      filterChain.doFilter(servletRequest, response);
    }
  }

  private void reportStatusOnly(
      final @NotNull IScopes scopes,
      final @NotNull HttpServletRequest request,
      final @NotNull HttpServletResponse response) {
    try {
      if (Boolean.TRUE.equals(request.getAttribute(REPORTED_ATTRIBUTE))) {
        return;
      }
      final int status = response.getStatus();
      if (status < 400 || status > 599) {
        return;
      }
      final BugTrackEvent event = new BugTrackEvent();
      event.setLevel(status >= 500 ? BugTrackLevel.ERROR : BugTrackLevel.WARNING);
      event.setTransaction(
          TransactionNameProviderUtils.provideTransactionName(
              transactionNameProvider, request, scopes.getOptions().getLogger()));
      final com.ciplnew.bugtracking.protocol.Message message = new com.ciplnew.bugtracking.protocol.Message();
      message.setMessage("HTTP " + status);
      message.setFormatted("HTTP " + status);
      event.setMessage(message);
      final com.ciplnew.bugtracking.protocol.BugTrackException exception = new com.ciplnew.bugtracking.protocol.BugTrackException();
      exception.setType("HTTP " + status);
      exception.setValue("HTTP " + status);
      event.setExceptions(java.util.Collections.singletonList(exception));
      event.setRequest(requestResolver.resolveBugTrackRequest(request));
      final com.ciplnew.bugtracking.protocol.Response responseContext = new com.ciplnew.bugtracking.protocol.Response();
      responseContext.setStatusCode(status);
      event.getContexts().setResponse(responseContext);
      event.setTag("http.status_code", String.valueOf(status));
      scopes.captureEvent(event);
      request.setAttribute(REPORTED_ATTRIBUTE, true);
    } catch (final Throwable e) {
      scopes
          .getOptions()
          .getLogger()
          .log(BugTrackLevel.ERROR, e, "Failed to report HTTP status");
    }
  }

  private void configureScope(
      final @NotNull IScopes scopes, final @NotNull HttpServletRequest request) {
    try {
      scopes.configureScope(scope -> {
        // set basic request information on the scope
        scope.setRequest(requestResolver.resolveBugTrackRequest(request));
        // transaction name is known at the later stage of request processing, thus it cannot
        // be set on the scope
        scope.addEventProcessor(
            new BugTrackRequestHttpServletRequestProcessor(
                transactionNameProvider, request, scopes.getOptions().getLogger()));
        // only if request caches body, add an event processor that sets body on the event
        // body is not on the scope, to avoid using memory when no event is triggered during
        // request processing
        if (request instanceof ContentCachingRequestWrapper) {
          scope.addEventProcessor(
              new RequestBodyExtractingEventProcessor(request, scopes.getOptions()));
        }
      });
    } catch (Throwable e) {
      scopes
          .getOptions()
          .getLogger()
          .log(BugTrackLevel.ERROR, "Failed to set scope for HTTP request", e);
    }
  }

  private @NotNull HttpServletRequest resolveHttpServletRequest(
      final @NotNull IScopes scopes, final @NotNull HttpServletRequest request) {
    if (scopes.getOptions().getDataCollectionResolver().isIncomingRequestBody()
        && qualifiesForCaching(request, scopes.getOptions().getMaxRequestBodySize())) {
      return new ContentCachingRequestWrapper(request);
    }
    return request;
  }

  private static boolean qualifiesForCaching(
      final @NotNull HttpServletRequest request, final @NotNull RequestSize maxRequestBodySize) {
    final int contentLength = request.getContentLength();
    final String contentType = request.getContentType();

    return maxRequestBodySize != RequestSize.NONE
        && contentLength != -1
        && contentType != null
        && shouldCacheMimeType(contentType)
        && ((maxRequestBodySize == SMALL && contentLength < 1000)
            || (maxRequestBodySize == MEDIUM && contentLength < 10000)
            || maxRequestBodySize == ALWAYS);
  }

  private static boolean shouldCacheMimeType(String contentType) {
    try {
      return MimeType.valueOf(contentType).isCompatibleWith(MediaType.APPLICATION_JSON)
          || MimeType.valueOf(contentType).isCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED);
    } catch (InvalidMimeTypeException e) {
      return false;
    }
  }

  static final class RequestBodyExtractingEventProcessor implements BugTrackEventProcessor {
    private final @NotNull RequestPayloadExtractor requestPayloadExtractor =
        new RequestPayloadExtractor();
    private final @NotNull HttpServletRequest request;
    private final @NotNull BugTrackOptions options;

    public RequestBodyExtractingEventProcessor(
        final @NotNull HttpServletRequest request, final @NotNull BugTrackOptions options) {
      this.request = Objects.requireNonNull(request, "request is required");
      this.options = Objects.requireNonNull(options, "options is required");
    }

    @Override
    public @NotNull BugTrackEvent process(@NotNull BugTrackEvent event, @NotNull Hint hint) {
      if (event.getRequest() != null
          && options.getDataCollectionResolver().isIncomingRequestBody()
          && qualifiesForCaching(request, options.getMaxRequestBodySize())) {
        event.getRequest().setData(requestPayloadExtractor.extract(request, options));
      }
      return event;
    }

    @Override
    public @Nullable Long getOrder() {
      return 3000L;
    }
  }
}
