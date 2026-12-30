package com.ciplnew.bugtracking.logger;

import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackLogLevel;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface ILoggerApi {

  void trace(final @Nullable String message, @Nullable Object... args);

  void debug(final @Nullable String message, @Nullable Object... args);

  void info(final @Nullable String message, @Nullable Object... args);

  void warn(final @Nullable String message, @Nullable Object... args);

  void error(final @Nullable String message, @Nullable Object... args);

  void fatal(final @Nullable String message, @Nullable Object... args);

  void log(@NotNull BugTrackLogLevel level, @Nullable String message, @Nullable Object... args);

  void log(
      @NotNull BugTrackLogLevel level,
      @Nullable BugTrackDate timestamp,
      @Nullable String message,
      @Nullable Object... args);

  void log(
      @NotNull BugTrackLogLevel level,
      @NotNull BugTrackLogParameters params,
      @Nullable String message,
      @Nullable Object... args);
}
