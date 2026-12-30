package com.ciplnew.bugtracking.spring.jakarta.webflux;

import com.ciplnew.bugtracking.IScope;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ITransaction;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.reactor.BugTrackReactorUtils;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/** Manages {@link IScope} in Webflux request processing. */
@ApiStatus.Experimental
public final class BugTrackWebFilterWithThreadLocalAccessor extends AbstractBugTrackWebFilter {

  public static final String TRACE_ORIGIN = "auto.spring_jakarta.webflux";

  public BugTrackWebFilterWithThreadLocalAccessor(final @NotNull IScopes scopes) {
    super(scopes);
  }

  @Override
  public Mono<Void> filter(
      final @NotNull ServerWebExchange serverWebExchange,
      final @NotNull WebFilterChain webFilterChain) {
    final @NotNull TransactionContainer transactionContainer = new TransactionContainer();
    return BugTrackReactorUtils.withBugTrackForkedRoots(
        webFilterChain
            .filter(serverWebExchange)
            .doFinally(__ ->
                doFinally(
                    serverWebExchange, BugTrack.getCurrentScopes(), transactionContainer.transaction))
            .doOnError(e -> doOnError(transactionContainer.transaction, e))
            .doFirst(() -> {
              doFirst(serverWebExchange, BugTrack.getCurrentScopes());
              final ITransaction transaction =
                  maybeStartTransaction(
                      BugTrack.getCurrentScopes(), serverWebExchange.getRequest(), TRACE_ORIGIN);
              transactionContainer.transaction = transaction;
            }));
  }

  private static class TransactionContainer {
    private volatile @Nullable ITransaction transaction;
  }
}
