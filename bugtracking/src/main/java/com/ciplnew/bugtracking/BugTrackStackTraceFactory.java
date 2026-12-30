package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.protocol.BugTrackStackFrame;
import com.ciplnew.bugtracking.util.CollectionUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** class responsible for converting Java StackTraceElements to BugTrackStackFrames */
@ApiStatus.Internal
public final class BugTrackStackTraceFactory {

  private static final int STACKTRACE_FRAME_LIMIT = 100;
  private final @NotNull BugTrackOptions options;

  public BugTrackStackTraceFactory(final @NotNull BugTrackOptions options) {
    this.options = options;
  }

  /**
   * convert an Array of Java StackTraceElements to a list of BugTrackStackFrames
   *
   * @param elements Array of Java StackTraceElements
   * @return list of BugTrackStackFrames or null if none
   */
  @Nullable
  public List<BugTrackStackFrame> getStackFrames(
      @Nullable final StackTraceElement[] elements, final boolean includeBugTrackFrames) {
    List<BugTrackStackFrame> bugtrackStackFrames = null;

    if (elements != null && elements.length > 0) {
      bugtrackStackFrames = new ArrayList<>();
      for (StackTraceElement item : elements) {
        if (item != null) {

          // we don't want to add our own frames
          final String className = item.getClassName();
          if (!includeBugTrackFrames
              && (className.startsWith("com.ciplnew.bugtracking.")
                  && !className.startsWith("com.ciplnew.bugtracking.samples.")
                  && !className.startsWith("com.ciplnew.bugtracking.mobile."))) {
            continue;
          }

          final BugTrackStackFrame bugtrackStackFrame = new BugTrackStackFrame();
          // https://docs.bugtrack.io/development/sdk-dev/features/#in-app-frames
          bugtrackStackFrame.setInApp(isInApp(className));
          bugtrackStackFrame.setModule(className);
          bugtrackStackFrame.setFunction(item.getMethodName());
          bugtrackStackFrame.setFilename(item.getFileName());
          // Protocol doesn't accept negative line numbers.
          // The runtime seem to use -2 as a way to signal a native method
          if (item.getLineNumber() >= 0) {
            bugtrackStackFrame.setLineno(item.getLineNumber());
          }
          bugtrackStackFrame.setNative(item.isNativeMethod());
          bugtrackStackFrames.add(bugtrackStackFrame);

          // hard cap to not exceed payload size limit
          if (bugtrackStackFrames.size() >= STACKTRACE_FRAME_LIMIT) {
            break;
          }
        }
      }
      Collections.reverse(bugtrackStackFrames);
    }

    return bugtrackStackFrames;
  }

  /**
   * Provides the logic to decide whether a className is part of the includes or excludes list of
   * strings. The bias is towards includes, meaning once a className starts with a prefix in the
   * includes list, it immediately returns, ignoring any counter entry in excludes.
   *
   * @param className the className
   * @return true if it is or false otherwise
   */
  @Nullable
  public static Boolean isInApp(
      final @Nullable String className,
      final @NotNull List<String> includes,
      final @NotNull List<String> excludes) {
    if (className == null || className.isEmpty()) {
      return true;
    }

    for (String include : includes) {
      if (className.startsWith(include)) {
        return true;
      }
    }

    for (String exclude : excludes) {
      if (className.startsWith(exclude)) {
        return false;
      }
    }

    return null;
  }

  /**
   * Returns if the className is InApp or not.
   *
   * @param className the className
   * @return true if it is or false otherwise
   */
  @Nullable
  public Boolean isInApp(final @Nullable String className) {
    return isInApp(className, options.getInAppIncludes(), options.getInAppExcludes());
  }

  /**
   * Returns the call stack leading to the exception, including in-app frames and excluding bugtrack
   * and system frames.
   *
   * @param exception an exception to get the call stack to
   * @return a list of bugtrack stack frames leading to the exception
   */
  @NotNull
  List<BugTrackStackFrame> getInAppCallStack(final @NotNull Throwable exception) {
    final StackTraceElement[] stacktrace = exception.getStackTrace();
    final List<BugTrackStackFrame> frames = getStackFrames(stacktrace, false);
    if (frames == null) {
      return Collections.emptyList();
    }

    final List<BugTrackStackFrame> inAppFrames =
        CollectionUtils.filterListEntries(frames, frame -> Boolean.TRUE.equals(frame.isInApp()));

    if (!inAppFrames.isEmpty()) {
      return inAppFrames;
    }

    // if inAppFrames is empty, most likely we're operating over an obfuscated app, just trying to
    // fallback to all the frames that are not system frames
    return CollectionUtils.filterListEntries(
        frames,
        frame -> {
          final String module = frame.getModule();
          boolean isSystemFrame = false;
          if (module != null) {
            isSystemFrame =
                module.startsWith("sun.")
                    || module.startsWith("java.")
                    || module.startsWith("android.")
                    || module.startsWith("com.android.");
          }
          return !isSystemFrame;
        });
  }

  @ApiStatus.Internal
  @NotNull
  public List<BugTrackStackFrame> getInAppCallStack() {
    return getInAppCallStack(new Exception());
  }
}
