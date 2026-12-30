package com.ciplnew.bugtracking.spring.jakarta;

import static com.ciplnew.bugtracking.TypeCheckHint.SPRING_RESOLVER_REQUEST;
import static com.ciplnew.bugtracking.TypeCheckHint.SPRING_RESOLVER_RESPONSE;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.exception.ExceptionMechanismException;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.spring.jakarta.tracing.TransactionNameProvider;
import com.ciplnew.bugtracking.util.Objects;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

/**
 * {@link HandlerExceptionResolver} implementation that will record any exception that a Spring
 * {@link org.springframework.web.servlet.mvc.Controller} throws to BugTrack. It then returns null,
 * which will let the other (default or custom) exception resolvers handle the actual error.
 */
@Open
public class BugTrackExceptionResolver implements HandlerExceptionResolver, Ordered {
  public static final String MECHANISM_TYPE = "Spring6ExceptionResolver";

  private final @NotNull IScopes scopes;
  private final @NotNull TransactionNameProvider transactionNameProvider;
  private final int order;

  public BugTrackExceptionResolver(
      final @NotNull IScopes scopes,
      final @NotNull TransactionNameProvider transactionNameProvider,
      final int order) {
    this.scopes = Objects.requireNonNull(scopes, "scopes are required");
    this.transactionNameProvider =
        Objects.requireNonNull(transactionNameProvider, "transactionNameProvider is required");
    this.order = order;
  }

  @Override
  public @Nullable ModelAndView resolveException(
      final @NotNull HttpServletRequest request,
      final @NotNull HttpServletResponse response,
      final @Nullable Object handler,
      final @NotNull Exception ex) {

    final BugTrackEvent event = createEvent(request, ex);
    attachHttpStatus(event, request, response, ex);
    final Hint hint = createHint(request, response);

    scopes.captureEvent(event, hint);
    request.setAttribute(BugTrackSpringFilter.REPORTED_ATTRIBUTE, true);

    // null = run other HandlerExceptionResolvers to actually handle the exception
    return null;
  }

  @Override
  public int getOrder() {
    return order;
  }

  @NotNull
  protected BugTrackEvent createEvent(
      final @NotNull HttpServletRequest request, final @NotNull Exception ex) {

    final Mechanism mechanism = new Mechanism();
    mechanism.setHandled(false);
    mechanism.setType(MECHANISM_TYPE);
    final Throwable throwable =
        new ExceptionMechanismException(mechanism, ex, Thread.currentThread());
    final BugTrackEvent event = new BugTrackEvent(throwable);
    event.setLevel(BugTrackLevel.FATAL);
    event.setTransaction(
        TransactionNameProviderUtils.provideTransactionName(
            transactionNameProvider, request, scopes.getOptions().getLogger()));

    return event;
  }

  @Nullable
  protected Hint createHint(
      final @NotNull HttpServletRequest request, final @NotNull HttpServletResponse response) {

    final Hint hint = new Hint();
    hint.set(SPRING_RESOLVER_REQUEST, request);
    hint.set(SPRING_RESOLVER_RESPONSE, response);

    return hint;
  }

  private void attachHttpStatus(
      final @NotNull BugTrackEvent event,
      final @NotNull HttpServletRequest request,
      final @NotNull HttpServletResponse response,
      final @NotNull Exception ex) {
    int status = response.getStatus();
    if (status < 400) {
      status = statusFromException(ex);
    }
    if (status < 400) {
      status = 500;
    }
    final com.ciplnew.bugtracking.protocol.Response responseContext = new com.ciplnew.bugtracking.protocol.Response();
    responseContext.setStatusCode(status);
    event.getContexts().setResponse(responseContext);
    event.setTag("http.status_code", String.valueOf(status));
    if (event.getRequest() == null) {
      event.setRequest(new com.ciplnew.bugtracking.spring.jakarta.BugTrackRequestResolver(scopes).resolveBugTrackRequest(request));
    }
  }

  private int statusFromException(final @NotNull Exception ex) {
    if (ex instanceof org.springframework.web.server.ResponseStatusException statusException) {
      return statusException.getStatusCode().value();
    }
    try {
      final java.lang.reflect.Method method = ex.getClass().getMethod("getStatusCode");
      final Object value = method.invoke(ex);
      if (value instanceof Number number) {
        return number.intValue();
      }
      if (value != null) {
        final java.lang.reflect.Method valueMethod = value.getClass().getMethod("value");
        final Object nested = valueMethod.invoke(value);
        if (nested instanceof Number number) {
          return number.intValue();
        }
      }
    } catch (final ReflectiveOperationException ignored) {
      // Fall through to the default status.
    }
    return -1;
  }
}
