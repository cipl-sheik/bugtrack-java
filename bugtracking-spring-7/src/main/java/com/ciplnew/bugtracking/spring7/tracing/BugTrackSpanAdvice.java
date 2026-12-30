package com.ciplnew.bugtracking.spring7.tracing;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.SpanOptions;
import com.ciplnew.bugtracking.SpanStatus;
import com.ciplnew.bugtracking.util.Objects;
import java.lang.reflect.Method;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.util.StringUtils;

/**
 * Creates a span from every bean method executed within {@link BugTrackTransaction}. Depending on the
 * configured pointcut, method either must or can be annotated with {@link BugTrackSpan}.
 */
@Open
public class BugTrackSpanAdvice implements MethodInterceptor {
  private static final String TRACE_ORIGIN = "auto.function.spring7.advice";
  private final @NotNull IScopes scopes;

  public BugTrackSpanAdvice() {
    this(ScopesAdapter.getInstance());
  }

  public BugTrackSpanAdvice(final @NotNull IScopes scopes) {
    this.scopes = Objects.requireNonNull(scopes, "scopes are required");
  }

  @SuppressWarnings("deprecation")
  @Override
  public @Nullable Object invoke(final @NotNull MethodInvocation invocation) throws Throwable {
    final ISpan activeSpan = scopes.getSpan();

    if (activeSpan == null || activeSpan.isNoOp()) {
      // there is no active transaction, we do not start new span
      return invocation.proceed();
    } else {
      final @Nullable Object target = invocation.getThis();
      final Method mostSpecificMethod =
          AopUtils.getMostSpecificMethod(
              invocation.getMethod(), target != null ? target.getClass() : null);
      final Class<?> targetClass = invocation.getMethod().getDeclaringClass();
      BugTrackSpan bugtrackingSpan = AnnotationUtils.findAnnotation(mostSpecificMethod, BugTrackSpan.class);
      if (bugtrackingSpan == null) {
        bugtrackingSpan =
            AnnotationUtils.findAnnotation(
                mostSpecificMethod.getDeclaringClass(), BugTrackSpan.class);
      }
      final String operation = resolveSpanOperation(targetClass, mostSpecificMethod, bugtrackingSpan);
      SpanOptions spanOptions = new SpanOptions();
      spanOptions.setOrigin(TRACE_ORIGIN);
      final ISpan span = activeSpan.startChild(operation, null, spanOptions);
      if (bugtrackingSpan != null && !StringUtils.isEmpty(bugtrackingSpan.description())) {
        span.setDescription(bugtrackingSpan.description());
      }
      try {
        final Object result = invocation.proceed();
        span.setStatus(SpanStatus.OK);
        return result;
      } catch (Throwable e) {
        span.setStatus(SpanStatus.INTERNAL_ERROR);
        span.setThrowable(e);
        throw e;
      } finally {
        span.finish();
      }
    }
  }

  @SuppressWarnings("deprecation")
  private String resolveSpanOperation(
      Class<?> targetClass, Method method, @Nullable BugTrackSpan bugtrackingSpan) {
    return bugtrackingSpan == null || StringUtils.isEmpty(bugtrackingSpan.value())
        ? targetClass.getSimpleName() + "." + method.getName()
        : bugtrackingSpan.value();
  }
}
