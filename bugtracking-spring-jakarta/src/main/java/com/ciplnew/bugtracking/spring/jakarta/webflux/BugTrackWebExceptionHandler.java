package com.ciplnew.bugtracking.spring.jakarta.webflux;

import static com.ciplnew.bugtracking.TypeCheckHint.WEBFLUX_EXCEPTION_HANDLER_EXCHANGE;
import static com.ciplnew.bugtracking.TypeCheckHint.WEBFLUX_EXCEPTION_HANDLER_REQUEST;
import static com.ciplnew.bugtracking.TypeCheckHint.WEBFLUX_EXCEPTION_HANDLER_RESPONSE;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.exception.ExceptionMechanismException;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.reactor.BugTrackReactorUtils;
import com.ciplnew.bugtracking.util.Objects;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.core.annotation.Order;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

/** Handles unhandled exceptions in Spring WebFlux integration. */
@Order(
    -2) // the DefaultErrorWebExceptionHandler provided by Spring Boot for error handling is ordered
// at -1
@ApiStatus.Experimental
public final class BugTrackWebExceptionHandler implements WebExceptionHandler {
  public static final String MECHANISM_TYPE = "Spring6WebFluxExceptionResolver";
  private final @NotNull IScopes scopes;

  public BugTrackWebExceptionHandler(final @NotNull IScopes scopes) {
    this.scopes = Objects.requireNonNull(scopes, "scopes are required");
  }

  @Override
  public @NotNull Mono<Void> handle(
      final @NotNull ServerWebExchange serverWebExchange, final @NotNull Throwable ex) {
    final @Nullable IScopes requestScopes =
        serverWebExchange.getAttributeOrDefault(BugTrackWebFilter.BUGTRACK_SCOPES_KEY, null);
    final @NotNull IScopes scopesToUse = requestScopes != null ? requestScopes : scopes;

    return BugTrackReactorUtils.withBugTrackScopes(
            Mono.just(ex)
                .map(it -> {
                  if (!(ex instanceof ResponseStatusException)) {
                    final Mechanism mechanism = new Mechanism();
                    mechanism.setType(MECHANISM_TYPE);
                    mechanism.setHandled(false);
                    final Throwable throwable =
                        new ExceptionMechanismException(mechanism, ex, Thread.currentThread());
                    final BugTrackEvent event = new BugTrackEvent(throwable);
                    event.setLevel(BugTrackLevel.FATAL);
                    event.setTransaction(
                        TransactionNameProvider.provideTransactionName(serverWebExchange));

                    final Hint hint = new Hint();
                    hint.set(WEBFLUX_EXCEPTION_HANDLER_REQUEST, serverWebExchange.getRequest());
                    hint.set(WEBFLUX_EXCEPTION_HANDLER_RESPONSE, serverWebExchange.getResponse());
                    hint.set(WEBFLUX_EXCEPTION_HANDLER_EXCHANGE, serverWebExchange);

                    scopes.captureEvent(event, hint);
                  }

                  return it;
                }),
            scopesToUse)
        .flatMap(it -> Mono.error(ex));
  }
}
