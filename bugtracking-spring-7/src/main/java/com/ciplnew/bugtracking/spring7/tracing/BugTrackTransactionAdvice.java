package com.ciplnew.bugtracking.spring7.tracing;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.ITransaction;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.SpanStatus;
import com.ciplnew.bugtracking.TransactionContext;
import com.ciplnew.bugtracking.TransactionOptions;
import com.ciplnew.bugtracking.protocol.TransactionNameSource;
import com.ciplnew.bugtracking.util.Objects;
import java.lang.reflect.Method;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.StringUtils;

/**
 * Reports execution of every bean method annotated with {@link BugTrackTransaction} or a execution of
 * a bean method within a class annotated with {@link BugTrackTransaction}.
 */
@ApiStatus.Internal
@Open
public class BugTrackTransactionAdvice implements MethodInterceptor {
  private static final String TRACE_ORIGIN = "auto.function.spring7.advice";

  private final @NotNull IScopes scopesBeforeForking;

  public BugTrackTransactionAdvice() {
    this(ScopesAdapter.getInstance());
  }

  public BugTrackTransactionAdvice(final @NotNull IScopes scopes) {
    this.scopesBeforeForking = Objects.requireNonNull(scopes, "scopes are required");
  }

  @SuppressWarnings("deprecation")
  @Override
  public @Nullable Object invoke(final @NotNull MethodInvocation invocation) throws Throwable {
    final @Nullable Object target = invocation.getThis();
    final Method mostSpecificMethod =
        AopUtils.getMostSpecificMethod(
            invocation.getMethod(), target != null ? target.getClass() : null);

    @Nullable
    BugTrackTransaction bugtrackingTransaction =
        AnnotationUtils.findAnnotation(mostSpecificMethod, BugTrackTransaction.class);
    if (bugtrackingTransaction == null) {
      bugtrackingTransaction =
          AnnotationUtils.findAnnotation(
              mostSpecificMethod.getDeclaringClass(), BugTrackTransaction.class);
    }

    final TransactionNameAndSource nameAndSource =
        resolveTransactionName(invocation, bugtrackingTransaction);

    final boolean isTransactionActive = isTransactionActive(scopesBeforeForking);

    if (isTransactionActive) {
      // transaction is already active, we do not start new transaction
      return invocation.proceed();
    } else {
      String operation;
      if (bugtrackingTransaction != null && !StringUtils.isEmpty(bugtrackingTransaction.operation())) {
        operation = bugtrackingTransaction.operation();
      } else {
        operation = "bean";
      }
      final @NotNull IScopes forkedScopes =
          scopesBeforeForking.forkedScopes("BugTrackTransactionAdvice");
      try (final @NotNull IBugTrackLifecycleToken ignored = forkedScopes.makeCurrent()) {
        final TransactionOptions transactionOptions = new TransactionOptions();
        transactionOptions.setBindToScope(true);
        transactionOptions.setOrigin(TRACE_ORIGIN);
        final ITransaction transaction =
            forkedScopes.startTransaction(
                new TransactionContext(nameAndSource.name, nameAndSource.source, operation),
                transactionOptions);
        try {
          final Object result = invocation.proceed();
          transaction.setStatus(SpanStatus.OK);
          return result;
        } catch (Throwable e) {
          transaction.setStatus(SpanStatus.INTERNAL_ERROR);
          transaction.setThrowable(e);
          throw e;
        } finally {
          transaction.finish();
        }
      }
    }
  }

  @SuppressWarnings("deprecation")
  private @NotNull TransactionNameAndSource resolveTransactionName(
      MethodInvocation invocation, @Nullable BugTrackTransaction bugtrackingTransaction) {
    if (bugtrackingTransaction == null || StringUtils.isEmpty(bugtrackingTransaction.value())) {
      final String name =
          invocation.getMethod().getDeclaringClass().getSimpleName()
              + "."
              + invocation.getMethod().getName();
      return new TransactionNameAndSource(name, TransactionNameSource.COMPONENT);
    } else {
      return new TransactionNameAndSource(bugtrackingTransaction.value(), TransactionNameSource.CUSTOM);
    }
  }

  private boolean isTransactionActive(final @NotNull IScopes scopes) {
    return scopes.getSpan() != null;
  }

  private static class TransactionNameAndSource {
    private final @NotNull String name;
    private final @NotNull TransactionNameSource source;

    TransactionNameAndSource(
        final @NotNull String name, final @NotNull TransactionNameSource source) {
      this.name = name;
      this.source = source;
    }
  }
}
