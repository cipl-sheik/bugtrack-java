package com.ciplnew.bugtracking.graphql22;

import graphql.ExecutionResult;
import graphql.execution.instrumentation.InstrumentationContext;
import graphql.execution.instrumentation.InstrumentationState;
import graphql.execution.instrumentation.parameters.InstrumentationCreateStateParameters;
import graphql.execution.instrumentation.parameters.InstrumentationExecuteOperationParameters;
import graphql.execution.instrumentation.parameters.InstrumentationExecutionParameters;
import graphql.execution.instrumentation.parameters.InstrumentationFieldFetchParameters;
import graphql.schema.DataFetcher;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.graphql.ExceptionReporter;
import com.ciplnew.bugtracking.graphql.BugTrackGraphqlInstrumentation;
import com.ciplnew.bugtracking.graphql.BugTrackSubscriptionHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

public final class BugTrackInstrumentation
    extends graphql.execution.instrumentation.SimplePerformantInstrumentation {

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-graphql-22", BuildConfig.VERSION_NAME);
  }

  /**
   * @deprecated please use {@link BugTrackGraphqlInstrumentation#BUGTRACK_SCOPES_CONTEXT_KEY}
   */
  @Deprecated
  public static final @NotNull String BUGTRACK_SCOPES_CONTEXT_KEY =
      BugTrackGraphqlInstrumentation.BUGTRACK_SCOPES_CONTEXT_KEY;

  /**
   * @deprecated please use {@link BugTrackGraphqlInstrumentation#BUGTRACK_EXCEPTIONS_CONTEXT_KEY}
   */
  @Deprecated
  public static final @NotNull String BUGTRACK_EXCEPTIONS_CONTEXT_KEY =
      BugTrackGraphqlInstrumentation.BUGTRACK_EXCEPTIONS_CONTEXT_KEY;

  private static final String TRACE_ORIGIN = "auto.graphql.graphql22";
  private final @NotNull BugTrackGraphqlInstrumentation instrumentation;

  /**
   * @param beforeSpan callback when a span is created
   * @param subscriptionHandler can report subscription errors
   * @param captureRequestBodyForNonSubscriptions false if request bodies should not be captured by
   *     this integration for query and mutation operations. This can be used to prevent unnecessary
   *     work by not adding the request body when another integration will add it anyways, as is the
   *     case with our spring integration for WebMVC.
   */
  public BugTrackInstrumentation(
      final @Nullable BugTrackGraphqlInstrumentation.BeforeSpanCallback beforeSpan,
      final @NotNull BugTrackSubscriptionHandler subscriptionHandler,
      final boolean captureRequestBodyForNonSubscriptions) {
    this(
        beforeSpan,
        subscriptionHandler,
        new ExceptionReporter(captureRequestBodyForNonSubscriptions),
        new ArrayList<>());
  }

  /**
   * @param beforeSpan callback when a span is created
   * @param subscriptionHandler can report subscription errors
   * @param captureRequestBodyForNonSubscriptions false if request bodies should not be captured by
   *     this integration for query and mutation operations. This can be used to prevent unnecessary
   *     work by not adding the request body when another integration will add it anyways, as is the
   *     case with our spring integration for WebMVC.
   * @param ignoredErrorTypes list of error types that should not be captured and sent to BugTrack
   */
  public BugTrackInstrumentation(
      final @Nullable BugTrackGraphqlInstrumentation.BeforeSpanCallback beforeSpan,
      final @NotNull BugTrackSubscriptionHandler subscriptionHandler,
      final boolean captureRequestBodyForNonSubscriptions,
      final @NotNull List<String> ignoredErrorTypes) {
    this(
        beforeSpan,
        subscriptionHandler,
        captureRequestBodyForNonSubscriptions,
        ignoredErrorTypes,
        false);
  }

  /**
   * @param beforeSpan callback when a span is created
   * @param subscriptionHandler can report subscription errors
   * @param captureRequestBodyForNonSubscriptions false if request bodies should not be captured by
   *     this integration for query and mutation operations
   * @param ignoredErrorTypes list of error types that should not be captured and sent to BugTrack
   * @param enableSpecificationErrorTypeFiltering whether ignored error types should also be matched
   *     against {@link graphql.ErrorClassification#toSpecification(graphql.GraphQLError)}
   */
  public BugTrackInstrumentation(
      final @Nullable BugTrackGraphqlInstrumentation.BeforeSpanCallback beforeSpan,
      final @NotNull BugTrackSubscriptionHandler subscriptionHandler,
      final boolean captureRequestBodyForNonSubscriptions,
      final @NotNull List<String> ignoredErrorTypes,
      final boolean enableSpecificationErrorTypeFiltering) {
    this(
        beforeSpan,
        subscriptionHandler,
        new ExceptionReporter(captureRequestBodyForNonSubscriptions),
        ignoredErrorTypes,
        enableSpecificationErrorTypeFiltering);
  }

  @TestOnly
  public BugTrackInstrumentation(
      final @Nullable BugTrackGraphqlInstrumentation.BeforeSpanCallback beforeSpan,
      final @NotNull BugTrackSubscriptionHandler subscriptionHandler,
      final @NotNull ExceptionReporter exceptionReporter,
      final @NotNull List<String> ignoredErrorTypes) {
    this(beforeSpan, subscriptionHandler, exceptionReporter, ignoredErrorTypes, false);
  }

  @TestOnly
  public BugTrackInstrumentation(
      final @Nullable BugTrackGraphqlInstrumentation.BeforeSpanCallback beforeSpan,
      final @NotNull BugTrackSubscriptionHandler subscriptionHandler,
      final @NotNull ExceptionReporter exceptionReporter,
      final @NotNull List<String> ignoredErrorTypes,
      final boolean enableSpecificationErrorTypeFiltering) {
    this.instrumentation =
        new BugTrackGraphqlInstrumentation(
            beforeSpan,
            subscriptionHandler,
            exceptionReporter,
            ignoredErrorTypes,
            enableSpecificationErrorTypeFiltering,
            TRACE_ORIGIN);
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("GraphQL-v22");
  }

  /**
   * @param subscriptionHandler can report subscription errors
   * @param captureRequestBodyForNonSubscriptions false if request bodies should not be captured by
   *     this integration for query and mutation operations. This can be used to prevent unnecessary
   *     work by not adding the request body when another integration will add it anyways, as is the
   *     case with our spring integration for WebMVC.
   */
  public BugTrackInstrumentation(
      final @NotNull BugTrackSubscriptionHandler subscriptionHandler,
      final boolean captureRequestBodyForNonSubscriptions) {
    this(null, subscriptionHandler, captureRequestBodyForNonSubscriptions);
  }

  @Override
  public @NotNull InstrumentationState createState(
      final @NotNull InstrumentationCreateStateParameters parameters) {
    return instrumentation.createState();
  }

  @Override
  public @Nullable InstrumentationContext<ExecutionResult> beginExecution(
      final @NotNull InstrumentationExecutionParameters parameters,
      final @NotNull InstrumentationState state) {
    final BugTrackGraphqlInstrumentation.TracingState tracingState =
        InstrumentationState.ofState(state);
    instrumentation.beginExecution(parameters, tracingState);
    return super.beginExecution(parameters, state);
  }

  @Override
  public @NotNull CompletableFuture<ExecutionResult> instrumentExecutionResult(
      final @NotNull ExecutionResult executionResult,
      final @NotNull InstrumentationExecutionParameters parameters,
      final @NotNull InstrumentationState state) {
    return super.instrumentExecutionResult(executionResult, parameters, state)
        .whenComplete((result, exception) -> {
          instrumentation.instrumentExecutionResultComplete(parameters, result, exception);
        });
  }

  @Override
  public @Nullable InstrumentationContext<ExecutionResult> beginExecuteOperation(
      final @NotNull InstrumentationExecuteOperationParameters parameters,
      final @NotNull InstrumentationState state) {
    instrumentation.beginExecuteOperation(parameters);
    return super.beginExecuteOperation(parameters, state);
  }

  @Override
  @SuppressWarnings({"FutureReturnValueIgnored"})
  public @NotNull DataFetcher<?> instrumentDataFetcher(
      final @NotNull DataFetcher<?> dataFetcher,
      final @NotNull InstrumentationFieldFetchParameters parameters,
      final @NotNull InstrumentationState state) {
    final BugTrackGraphqlInstrumentation.TracingState tracingState =
        InstrumentationState.ofState(state);
    return instrumentation.instrumentDataFetcher(dataFetcher, parameters, tracingState);
  }

  /**
   * @deprecated please use {@link BugTrackGraphqlInstrumentation.BeforeSpanCallback}
   */
  @Deprecated
  @FunctionalInterface
  public interface BeforeSpanCallback extends BugTrackGraphqlInstrumentation.BeforeSpanCallback {}
}
