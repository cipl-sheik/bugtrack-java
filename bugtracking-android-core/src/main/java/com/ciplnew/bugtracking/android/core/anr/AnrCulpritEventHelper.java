package com.ciplnew.bugtracking.android.core.anr;

import com.ciplnew.bugtracking.BugTrackExceptionFactory;
import com.ciplnew.bugtracking.android.core.ApplicationNotResponding;
import com.ciplnew.bugtracking.exception.ExceptionMechanismException;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.protocol.BugTrackException;
import com.ciplnew.bugtracking.protocol.BugTrackStackFrame;
import com.ciplnew.bugtracking.protocol.BugTrackStackTrace;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class AnrCulpritEventHelper {

  private final @NotNull BugTrackExceptionFactory exceptionFactory;

  public AnrCulpritEventHelper(final @NotNull BugTrackExceptionFactory exceptionFactory) {
    this.exceptionFactory = exceptionFactory;
  }

  /**
   * The exception message is the class and method of the top frame of the culprit stack.
   *
   * @return the exceptions, or {@code null} if the culprit stack is empty
   */
  public @Nullable List<BugTrackException> toBugTrackExceptions(
      final @NotNull AggregatedStackTrace culprit, final @NotNull Mechanism mechanism) {
    final @NotNull StackTraceElement[] stack = culprit.getStack();
    if (stack.length == 0) {
      return null;
    }
    final @NotNull StackTraceElement top = stack[0];
    final @NotNull ApplicationNotResponding exception =
        new ApplicationNotResponding(top.getClassName() + "." + top.getMethodName());
    exception.setStackTrace(stack);

    return exceptionFactory.getBugTrackExceptions(
        new ExceptionMechanismException(mechanism, exception, null, false));
  }

  /**
   * A frame is a system frame if it is not in app and its module is a Java, Kotlin, or Android
   * framework package, see {@link AnrCulpritIdentifier#isSystemFrame(String)}.
   *
   * @return {@code true} if there is at least one exception and none of their frames is an app
   *     frame
   */
  public static boolean hasOnlySystemFrames(final @Nullable List<BugTrackException> exceptions) {
    if (exceptions == null || exceptions.isEmpty()) {
      return false;
    }

    for (final @NotNull BugTrackException exception : exceptions) {
      final @Nullable BugTrackStackTrace stacktrace = exception.getStacktrace();
      if (stacktrace != null) {
        final @Nullable List<BugTrackStackFrame> frames = stacktrace.getFrames();
        if (frames != null && !frames.isEmpty()) {
          for (final @NotNull BugTrackStackFrame frame : frames) {
            if (frame.isInApp() != null && frame.isInApp()) {
              return false;
            }
            final @Nullable String module = frame.getModule();
            if (module != null && !AnrCulpritIdentifier.isSystemFrame(module)) {
              return false;
            }
          }
        }
      }
    }
    return true;
  }
}
