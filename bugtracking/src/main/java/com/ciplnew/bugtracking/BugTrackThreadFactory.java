package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.protocol.BugTrackStackFrame;
import com.ciplnew.bugtracking.protocol.BugTrackStackTrace;
import com.ciplnew.bugtracking.protocol.BugTrackThread;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

/** class responsible for converting Java Threads to BugTrackThreads */
@ApiStatus.Internal
public final class BugTrackThreadFactory {

  /** the BugTrackStackTraceFactory */
  private final @NotNull BugTrackStackTraceFactory bugtrackStackTraceFactory;

  /**
   * ctor BugTrackThreadFactory that takes a BugTrackStackTraceFactory
   *
   * @param bugtrackStackTraceFactory the BugTrackStackTraceFactory
   */
  public BugTrackThreadFactory(final @NotNull BugTrackStackTraceFactory bugtrackStackTraceFactory) {
    this.bugtrackStackTraceFactory = bugtrackStackTraceFactory;
  }

  /**
   * Converts the current thread to a BugTrackThread, it assumes its being called from the captured
   * thread.
   *
   * @return a list of BugTrackThread with a single item or null
   */
  @Nullable
  List<BugTrackThread> getCurrentThread(final boolean attachStackTrace) {
    final Map<Thread, StackTraceElement[]> threads = new HashMap<>();
    final Thread currentThread = Thread.currentThread();
    threads.put(currentThread, currentThread.getStackTrace());

    return getCurrentThreads(threads, null, false, attachStackTrace);
  }

  /**
   * Converts a list of all current threads to a list of BugTrackThread Assumes its being called from
   * the crashed thread.
   *
   * @param mechanismThreadIds list of threadIds that came from exception mechanism
   * @param ignoreCurrentThread if the current thread should be ignored when marking threads as
   *     crashed. This is the case for e.g. watchdog threads which are not the one erroring.
   * @return a list of BugTrackThread
   */
  @Nullable
  List<BugTrackThread> getCurrentThreads(
      final @Nullable List<Long> mechanismThreadIds,
      final boolean ignoreCurrentThread,
      final boolean attachStackTrace) {
    return getCurrentThreads(
        Thread.getAllStackTraces(), mechanismThreadIds, ignoreCurrentThread, attachStackTrace);
  }

  @Nullable
  List<BugTrackThread> getCurrentThreads(
      final @Nullable List<Long> mechanismThreadIds, final boolean attachStackTrace) {
    return getCurrentThreads(
        Thread.getAllStackTraces(), mechanismThreadIds, false, attachStackTrace);
  }

  /**
   * Converts a list of all current threads to a list of BugTrackThread Assumes its being called from
   * the crashed thread.
   *
   * @param threads a map with all the current threads and stacktraces
   * @param mechanismThreadIds list of threadIds that came from exception mechanism
   * @param ignoreCurrentThread if the current thread should be ignored when marking threads as
   *     crashed. This is the case for e.g. watchdog threads which are not the one erroring.
   * @return a list of BugTrackThread or null if none
   */
  // temp fix for JDK 21: Identifies the current thread by identity.
  @SuppressWarnings("ReferenceEquality")
  @TestOnly
  @Nullable
  List<BugTrackThread> getCurrentThreads(
      final @NotNull Map<Thread, StackTraceElement[]> threads,
      final @Nullable List<Long> mechanismThreadIds,
      final boolean ignoreCurrentThread,
      final boolean attachStackTrace) {
    List<BugTrackThread> result = null;

    final Thread currentThread = Thread.currentThread();

    if (!threads.isEmpty()) {
      result = new ArrayList<>();

      // https://issuetracker.google.com/issues/64122757
      if (!threads.containsKey(currentThread)) {
        threads.put(currentThread, currentThread.getStackTrace());
      }

      for (Map.Entry<Thread, StackTraceElement[]> item : threads.entrySet()) {

        final Thread thread = item.getKey();
        final boolean crashed =
            (thread == currentThread && !ignoreCurrentThread)
                || (mechanismThreadIds != null
                    && mechanismThreadIds.contains(thread.getId())
                    && !ignoreCurrentThread);

        result.add(getBugTrackThread(crashed, item.getValue(), item.getKey(), attachStackTrace));
      }
    }

    return result;
  }

  /**
   * Converts a current thread to a BugTrackThread
   *
   * @param crashed if its the thread that has crashed or not
   * @param stackFramesElements the stack traces of the current thread
   * @param thread the thread to be converted
   * @return a BugTrackThread
   */
  private @NotNull BugTrackThread getBugTrackThread(
      final boolean crashed,
      final @NotNull StackTraceElement[] stackFramesElements,
      final @NotNull Thread thread,
      final boolean attachStacktrace) {
    final BugTrackThread bugtrackThread = new BugTrackThread();

    bugtrackThread.setName(thread.getName());
    bugtrackThread.setPriority(thread.getPriority());
    bugtrackThread.setId(thread.getId());
    bugtrackThread.setDaemon(thread.isDaemon());
    bugtrackThread.setState(thread.getState().name());
    bugtrackThread.setCrashed(crashed);

    if (attachStacktrace) {
      final List<BugTrackStackFrame> frames =
          bugtrackStackTraceFactory.getStackFrames(stackFramesElements, false);

      if (frames != null && !frames.isEmpty()) {
        final BugTrackStackTrace bugtrackStackTrace = new BugTrackStackTrace(frames);
        // threads are always gotten either via Thread.currentThread() or Thread.getAllStackTraces()
        bugtrackStackTrace.setSnapshot(true);

        bugtrackThread.setStacktrace(bugtrackStackTrace);
      }
    }

    return bugtrackThread;
  }
}
