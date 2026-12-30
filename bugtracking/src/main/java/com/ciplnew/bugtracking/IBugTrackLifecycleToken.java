package com.ciplnew.bugtracking;

public interface IBugTrackLifecycleToken extends AutoCloseable {

  // overridden to not have a checked exception on the method.
  @Override
  void close();
}
