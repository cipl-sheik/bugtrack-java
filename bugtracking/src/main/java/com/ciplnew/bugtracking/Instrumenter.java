package com.ciplnew.bugtracking;

/**
 * Which framework is responsible for instrumenting. This includes starting and stopping of
 * transactions and spans.
 */
public enum Instrumenter {
  BUGTRACK,

  /** OpenTelemetry */
  OTEL
}
