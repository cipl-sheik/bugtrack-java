package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.BugTrackOptions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An Adapter for making Class.forName testable
 *
 * @deprecated please use {@link com.ciplnew.bugtracking.util.LoadClass} instead.
 */
@Deprecated
public final class LoadClass extends com.ciplnew.bugtracking.util.LoadClass {

  private final com.ciplnew.bugtracking.util.LoadClass delegate;

  public LoadClass() {
    delegate = new com.ciplnew.bugtracking.util.LoadClass();
  }

  /**
   * Try to load a class via reflection
   *
   * @param clazz the full class name
   * @param logger an instance of ILogger
   * @return a Class<?> if it's available, or null
   */
  @Override
  public @Nullable Class<?> loadClass(final @NotNull String clazz, final @Nullable ILogger logger) {
    return delegate.loadClass(clazz, logger);
  }

  @Override
  public boolean isClassAvailable(final @NotNull String clazz, final @Nullable ILogger logger) {
    return delegate.isClassAvailable(clazz, logger);
  }

  @Override
  public boolean isClassAvailable(
      final @NotNull String clazz, final @Nullable BugTrackOptions options) {
    return delegate.isClassAvailable(clazz, options);
  }
}
