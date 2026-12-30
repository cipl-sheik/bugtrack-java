package com.ciplnew.bugtracking.spring.jakarta.webflux;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScope;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ITransaction;
import com.ciplnew.bugtracking.BugTrack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/** Manages {@link IScope} in Webflux request processing. */
@ApiStatus.Experimental
@Open
public class BugTrackWebFilter extends AbstractBugTrackWebFilter {

  private static final String TRACE_ORIGIN = "auto.spring_jakarta.webflux";

  public BugTrackWebFilter(final @NotNull IScopes scopes) {
    super(scopes);
  }

  @Override
  public Mono<Void> filter(
      final @NotNull ServerWebExchange serverWebExchange,
      final @NotNull WebFilterChain webFilterChain) {
    @NotNull IScopes requestScopes = BugTrack.forkedRootScopes("request.webflux");
    final ServerHttpRequest request = serverWebExchange.getRequest();
    final @Nullable ITransaction transaction =
        maybeStartTransaction(requestScopes, request, TRACE_ORIGIN);
    return webFilterChain
        .filter(serverWebExchange)
        .doFinally(__ -> doFinally(serverWebExchange, requestScopes, transaction))
        .doOnError(e -> doOnError(transaction, e))
        .doFirst(() -> {
          BugTrack.setCurrentScopes(requestScopes);
          doFirst(serverWebExchange, requestScopes);
        });
  }
}
