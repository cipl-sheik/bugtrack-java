package com.ciplnew.bugtracking.logger;

import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackLogLevel;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class NoOpLoggerApi implements ILoggerApi {

  private static final NoOpLoggerApi instance = new NoOpLoggerApi();

  private NoOpLoggerApi() {}

  public static NoOpLoggerApi getInstance() {
    return instance;
  }

  @Override
  public void trace(@Nullable String message, @Nullable Object... args) {
    // do nothing
  }

  @Override
  public void debug(@Nullable String message, @Nullable Object... args) {
    // do nothing
  }

  @Override
  public void info(@Nullable String message, @Nullable Object... args) {
    // do nothing
  }

  @Override
  public void warn(@Nullable String message, @Nullable Object... args) {
    // do nothing
  }

  @Override
  public void error(@Nullable String message, @Nullable Object... args) {
    // do nothing
  }

  @Override
  public void fatal(@Nullable String message, @Nullable Object... args) {
    // do nothing
  }

  @Override
  public void log(
      @NotNull BugTrackLogLevel level, @Nullable String message, @Nullable Object... args) {
    // do nothing
  }

  @Override
  public void log(
      @NotNull BugTrackLogLevel level,
      @Nullable BugTrackDate timestamp,
      @Nullable String message,
      @Nullable Object... args) {
    // do nothing
  }

  @Override
  public void log(
      @NotNull BugTrackLogLevel level,
      @NotNull BugTrackLogParameters params,
      @Nullable String message,
      @Nullable Object... args) {
    // do nothing
  }
}
