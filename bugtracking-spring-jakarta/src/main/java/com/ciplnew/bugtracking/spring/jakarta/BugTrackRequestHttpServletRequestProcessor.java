package com.ciplnew.bugtracking.spring.jakarta;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.spring.jakarta.tracing.TransactionNameProvider;
import com.ciplnew.bugtracking.util.Objects;
import jakarta.servlet.http.HttpServletRequest;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Attaches transaction name from the HTTP request to {@link BugTrackEvent}. */
@Open
public class BugTrackRequestHttpServletRequestProcessor implements BugTrackEventProcessor {
  private final @NotNull TransactionNameProvider transactionNameProvider;
  private final @NotNull HttpServletRequest request;
  private final @NotNull ILogger logger;

  public BugTrackRequestHttpServletRequestProcessor(
      final @NotNull TransactionNameProvider transactionNameProvider,
      final @NotNull HttpServletRequest request) {
    this(transactionNameProvider, request, ScopesAdapter.getInstance().getOptions().getLogger());
  }

  BugTrackRequestHttpServletRequestProcessor(
      final @NotNull TransactionNameProvider transactionNameProvider,
      final @NotNull HttpServletRequest request,
      final @NotNull ILogger logger) {
    this.transactionNameProvider =
        Objects.requireNonNull(transactionNameProvider, "transactionNameProvider is required");
    this.request = Objects.requireNonNull(request, "request is required");
    this.logger = Objects.requireNonNull(logger, "logger is required");
  }

  @Override
  public @NotNull BugTrackEvent process(final @NotNull BugTrackEvent event, final @NotNull Hint hint) {
    if (event.getTransaction() == null) {
      event.setTransaction(
          TransactionNameProviderUtils.provideTransactionName(
              transactionNameProvider, request, logger));
    }
    return event;
  }

  @Override
  public @Nullable Long getOrder() {
    return 5000L;
  }
}
