package com.ciplnew.bugtracking.spring7.exception;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.exception.ExceptionMechanismException;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.util.Objects;
import java.lang.reflect.Method;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotationUtils;

/**
 * Captures an exception passed to a bean method annotated with {@link
 * BugTrackCaptureExceptionParameter}.
 */
@ApiStatus.Internal
@Open
public class BugTrackCaptureExceptionParameterAdvice implements MethodInterceptor {
  private static final String MECHANISM_TYPE = "BugTrackSpring7CaptureExceptionParameterAdvice";
  private final @NotNull IScopes scopes;

  public BugTrackCaptureExceptionParameterAdvice() {
    this(ScopesAdapter.getInstance());
  }

  public BugTrackCaptureExceptionParameterAdvice(final @NotNull IScopes scopes) {
    this.scopes = Objects.requireNonNull(scopes, "scopes are required");
  }

  @Override
  public @Nullable Object invoke(final @NotNull MethodInvocation invocation) throws Throwable {
    final @Nullable Object target = invocation.getThis();
    final Method mostSpecificMethod =
        AopUtils.getMostSpecificMethod(
            invocation.getMethod(), target != null ? target.getClass() : null);
    BugTrackCaptureExceptionParameter bugtrackingCaptureExceptionParameter =
        AnnotationUtils.findAnnotation(mostSpecificMethod, BugTrackCaptureExceptionParameter.class);

    if (bugtrackingCaptureExceptionParameter != null) {
      Object[] args = invocation.getArguments();
      for (Object arg : args) {
        if (arg instanceof Exception exception) {
          captureException(exception);
          break;
        }
      }
    }

    return invocation.proceed();
  }

  private void captureException(final @NotNull Throwable throwable) {
    final Mechanism mechanism = new Mechanism();
    mechanism.setType(MECHANISM_TYPE);
    mechanism.setHandled(true);
    final Throwable mechanismException =
        new ExceptionMechanismException(mechanism, throwable, Thread.currentThread());
    scopes.captureException(mechanismException);
  }
}
