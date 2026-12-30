package com.ciplnew.bugtracking.graphql;

import graphql.ExecutionResult;
import graphql.execution.instrumentation.InstrumentationContext;
import graphql.execution.instrumentation.InstrumentationState;
import graphql.execution.instrumentation.parameters.InstrumentationExecuteOperationParameters;
import graphql.execution.instrumentation.parameters.InstrumentationExecutionParameters;
import graphql.execution.instrumentation.parameters.InstrumentationFieldFetchParameters;
import graphql.schema.DataFetcher;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

@SuppressWarnings("deprecation")
public final class BugTrackInstrumentation
    extends graphql.execution.instrumentation.SimpleInstrumentation {

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-graphql", BuildConfig.VERSION_NAME);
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

  private static final String TRACE_ORIGIN = "auto.graphql.graphql";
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
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("GraphQL");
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
  public @NotNull InstrumentationState createState() {
    return instrumentation.createState();
  }

  @Override
  public @NotNull InstrumentationContext<ExecutionResult> beginExecution(
      final @NotNull InstrumentationExecutionParameters parameters) {
    final BugTrackGraphqlInstrumentation.TracingState tracingState =
        parameters.getInstrumentationState();
    instrumentation.beginExecution(parameters, tracingState);
    return super.beginExecution(parameters);
  }

  @Override
  public CompletableFuture<ExecutionResult> instrumentExecutionResult(
      ExecutionResult executionResult, InstrumentationExecutionParameters parameters) {
    return super.instrumentExecutionResult(executionResult, parameters)
        .whenComplete((result, exception) -> {
          instrumentation.instrumentExecutionResultComplete(parameters, result, exception);
        });
  }

  @Override
  public @NotNull InstrumentationContext<ExecutionResult> beginExecuteOperation(
      final @NotNull InstrumentationExecuteOperationParameters parameters) {
    instrumentation.beginExecuteOperation(parameters);
    return super.beginExecuteOperation(parameters);
  }

  @Override
  @SuppressWarnings({"FutureReturnValueIgnored", "deprecation"})
  public @NotNull DataFetcher<?> instrumentDataFetcher(
      final @NotNull DataFetcher<?> dataFetcher,
      final @NotNull InstrumentationFieldFetchParameters parameters) {
    final BugTrackGraphqlInstrumentation.TracingState tracingState =
        parameters.getInstrumentationState();
    return instrumentation.instrumentDataFetcher(dataFetcher, parameters, tracingState);
  }

  /**
   * @deprecated please use {@link BugTrackGraphqlInstrumentation.BeforeSpanCallback}
   */
  @Deprecated
  @FunctionalInterface
  public interface BeforeSpanCallback extends BugTrackGraphqlInstrumentation.BeforeSpanCallback {}
}
