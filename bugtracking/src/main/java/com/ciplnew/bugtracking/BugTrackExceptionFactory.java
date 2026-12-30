package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.exception.ExceptionMechanismException;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.protocol.BugTrackException;
import com.ciplnew.bugtracking.protocol.BugTrackStackFrame;
import com.ciplnew.bugtracking.protocol.BugTrackStackTrace;
import com.ciplnew.bugtracking.protocol.BugTrackThread;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/** class responsible for converting Java Throwable to BugTrackExceptions */
@ApiStatus.Internal
public final class BugTrackExceptionFactory {

  /** the BugTrackStackTraceFactory */
  private final @NotNull BugTrackStackTraceFactory bugtrackStackTraceFactory;

  /**
   * ctor BugTrackExceptionFactory
   *
   * @param bugtrackStackTraceFactory the bugtrackStackTraceFactory
   */
  public BugTrackExceptionFactory(final @NotNull BugTrackStackTraceFactory bugtrackStackTraceFactory) {
    this.bugtrackStackTraceFactory = bugtrackStackTraceFactory;
  }

  @NotNull
  public List<BugTrackException> getBugTrackExceptionsFromThread(
      final @NotNull BugTrackThread thread,
      final @NotNull Mechanism mechanism,
      final @NotNull Throwable throwable) {
    final BugTrackStackTrace threadStacktrace = thread.getStacktrace();
    if (threadStacktrace == null) {
      return new ArrayList<>(0);
    }
    final List<BugTrackException> exceptions = new ArrayList<>(1);
    exceptions.add(
        getBugTrackException(
            throwable, mechanism, thread.getId(), threadStacktrace.getFrames(), true));
    return exceptions;
  }

  /**
   * Creates a new instance from the given {@code throwable}.
   *
   * @param throwable the {@link Throwable} to build this instance from
   */
  @NotNull
  public List<BugTrackException> getBugTrackExceptions(final @NotNull Throwable throwable) {
    return getBugTrackExceptions(extractExceptionQueue(throwable));
  }

  /**
   * Creates a new instance from the given {@code exceptions}.
   *
   * @param exceptions a {@link Deque} of {@link BugTrackException} to build this instance from
   */
  private @NotNull List<BugTrackException> getBugTrackExceptions(
      final @NotNull Deque<BugTrackException> exceptions) {
    return new ArrayList<>(exceptions);
  }

  /**
   * Creates a BugTrack exception based on a Java Throwable.
   *
   * <p>The {@code childExceptionStackTrace} parameter is used to define the common frames with the
   * child exception (Exception caused by {@code throwable}).
   *
   * @param throwable Java exception to send to BugTrack.
   * @param exceptionMechanism The optional {@link Mechanism} of the {@code throwable}. Or null if
   *     none exist.
   * @param threadId The optional id of a {@link Thread} which the exception originated. Or null if
   *     not known.
   * @param frames stack frames that should be assigned to the stacktrace of this exception.
   * @param snapshot if the captured {@link java.lang.Thread}'s stacktrace is a snapshot, See {@link
   *     BugTrackStackTrace#getSnapshot()}
   */
  private @NotNull BugTrackException getBugTrackException(
      @NotNull final Throwable throwable,
      @Nullable final Mechanism exceptionMechanism,
      @Nullable final Long threadId,
      @Nullable final List<BugTrackStackFrame> frames,
      final boolean snapshot) {

    final Package exceptionPackage = throwable.getClass().getPackage();
    final String fullClassName = throwable.getClass().getName();

    final BugTrackException exception = new BugTrackException();

    final String exceptionMessage = throwable.getMessage();

    final String exceptionClassName =
        exceptionPackage != null
            ? fullClassName.replace(exceptionPackage.getName() + ".", "")
            : fullClassName;

    final String exceptionPackageName =
        exceptionPackage != null ? exceptionPackage.getName() : null;

    if (frames != null && !frames.isEmpty()) {
      final BugTrackStackTrace bugtrackStackTrace = new BugTrackStackTrace(frames);
      if (snapshot) {
        bugtrackStackTrace.setSnapshot(true);
      }
      exception.setStacktrace(bugtrackStackTrace);
    }

    exception.setThreadId(threadId);
    exception.setType(exceptionClassName);
    exception.setMechanism(exceptionMechanism);
    exception.setModule(exceptionPackageName);
    exception.setValue(exceptionMessage);

    return exception;
  }

  /**
   * Transforms a {@link Throwable} into a Queue of {@link BugTrackException}.
   *
   * <p>Multiple values represent chained exceptions and should be sorted oldest to newest.
   *
   * @param throwable throwable to transform in a queue of exceptions.
   * @return a queue of exception with StackTrace.
   */
  @TestOnly
  @NotNull
  Deque<BugTrackException> extractExceptionQueue(final @NotNull Throwable throwable) {
    return extractExceptionQueueInternal(
        throwable, new AtomicInteger(-1), new HashSet<>(), new ArrayDeque<>(), null);
  }

  Deque<BugTrackException> extractExceptionQueueInternal(
      final @NotNull Throwable throwable,
      final @NotNull AtomicInteger exceptionId,
      final @NotNull Set<Throwable> circularityDetector,
      final @NotNull Deque<BugTrackException> exceptions,
      @Nullable String mechanismTypeOverride) {
    Mechanism exceptionMechanism;
    Thread thread;

    Throwable currentThrowable = throwable;
    int parentId = exceptionId.get();

    // Stack the exceptions to send them in the reverse order
    while (currentThrowable != null && circularityDetector.add(currentThrowable)) {
      boolean snapshot = false;
      final @NotNull String mechanismType =
          mechanismTypeOverride == null ? "chained" : mechanismTypeOverride;
      if (currentThrowable instanceof ExceptionMechanismException) {
        // this is for ANR I believe
        ExceptionMechanismException exceptionMechanismThrowable =
            (ExceptionMechanismException) currentThrowable;
        exceptionMechanism = exceptionMechanismThrowable.getExceptionMechanism();
        currentThrowable = exceptionMechanismThrowable.getThrowable();
        thread = exceptionMechanismThrowable.getThread();
        snapshot = exceptionMechanismThrowable.isSnapshot();
      } else {
        exceptionMechanism = new Mechanism();
        thread = Thread.currentThread();
      }

      final boolean includeBugTrackFrames = Boolean.FALSE.equals(exceptionMechanism.isHandled());
      final List<BugTrackStackFrame> frames =
          bugtrackStackTraceFactory.getStackFrames(
              currentThrowable.getStackTrace(), includeBugTrackFrames);
      final @Nullable Long threadId = thread != null ? thread.getId() : null;
      BugTrackException exception =
          getBugTrackException(currentThrowable, exceptionMechanism, threadId, frames, snapshot);
      exceptions.addFirst(exception);

      if (exceptionMechanism.getType() == null) {
        exceptionMechanism.setType(mechanismType);
      }

      if (exceptionId.get() >= 0) {
        exceptionMechanism.setParentId(parentId);
      }

      final int currentExceptionId = exceptionId.incrementAndGet();
      exceptionMechanism.setExceptionId(currentExceptionId);

      Throwable[] suppressed = currentThrowable.getSuppressed();
      if (suppressed != null && suppressed.length > 0) {
        // Disabled for now as it causes grouping in BugTrack to sometimes use
        // the suppressed exception as main exception.
        // exceptionMechanism.setExceptionGroup(true);
        for (Throwable suppressedThrowable : suppressed) {
          extractExceptionQueueInternal(
              suppressedThrowable, exceptionId, circularityDetector, exceptions, "suppressed");
        }
      }
      currentThrowable = currentThrowable.getCause();
      parentId = currentExceptionId;
      mechanismTypeOverride = null;
    }

    return exceptions;
  }
}
