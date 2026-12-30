package com.ciplnew.bugtracking.hints;

public interface Retryable {
  boolean isRetry();

  void setRetry(boolean retry);
}
