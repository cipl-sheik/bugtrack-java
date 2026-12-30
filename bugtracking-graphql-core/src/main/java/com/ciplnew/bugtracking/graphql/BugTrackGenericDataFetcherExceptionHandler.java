package com.ciplnew.bugtracking.graphql;

import graphql.execution.DataFetcherExceptionHandler;
import graphql.execution.DataFetcherExceptionHandlerParameters;
import graphql.execution.DataFetcherExceptionHandlerResult;
import com.ciplnew.bugtracking.IScopes;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Captures exceptions that occur during data fetching, passes them to BugTrack and invokes a delegate
 * exception handler.
 */
public final class BugTrackGenericDataFetcherExceptionHandler implements DataFetcherExceptionHandler {
  private final @NotNull BugTrackGraphqlExceptionHandler handler;

  public BugTrackGenericDataFetcherExceptionHandler(
      final @Nullable IScopes scopes, final @NotNull DataFetcherExceptionHandler delegate) {
    this.handler = new BugTrackGraphqlExceptionHandler(delegate);
  }

  public BugTrackGenericDataFetcherExceptionHandler(
      final @NotNull DataFetcherExceptionHandler delegate) {
    this(null, delegate);
  }

  @SuppressWarnings("deprecation")
  public @Nullable DataFetcherExceptionHandlerResult onException(
      final @NotNull DataFetcherExceptionHandlerParameters handlerParameters) {
    CompletableFuture<DataFetcherExceptionHandlerResult> futureResult =
        handleException(handlerParameters);

    if (futureResult != null) {
      try {
        return futureResult.get();
      } catch (InterruptedException | ExecutionException e) {
        return null;
      }
    } else {
      return null;
    }
  }

  @Override
  public @Nullable CompletableFuture<DataFetcherExceptionHandlerResult> handleException(
      DataFetcherExceptionHandlerParameters handlerParameters) {
    return handler.handleException(
        handlerParameters.getException(),
        handlerParameters.getDataFetchingEnvironment(),
        handlerParameters);
  }
}
