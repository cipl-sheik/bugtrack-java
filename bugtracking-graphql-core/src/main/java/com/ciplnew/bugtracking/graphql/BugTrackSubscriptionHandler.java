package com.ciplnew.bugtracking.graphql;

import graphql.execution.instrumentation.parameters.InstrumentationFieldFetchParameters;
import com.ciplnew.bugtracking.IScopes;
import org.jetbrains.annotations.NotNull;

public interface BugTrackSubscriptionHandler {
  @NotNull
  Object onSubscriptionResult(
      @NotNull Object result,
      @NotNull IScopes scopes,
      @NotNull ExceptionReporter exceptionReporter,
      @NotNull InstrumentationFieldFetchParameters parameters);
}
