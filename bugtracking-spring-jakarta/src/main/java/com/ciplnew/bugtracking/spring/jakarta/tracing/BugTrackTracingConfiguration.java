package com.ciplnew.bugtracking.spring.jakarta.tracing;

import com.jakewharton.nopen.annotation.Open;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Provides infrastructure beans for creating transactions and spans around bean methods annotated
 * with {@link BugTrackTransaction} and {@link BugTrackSpan}.
 */
@Configuration
@Import({
  BugTrackAdviceConfiguration.class,
  BugTrackSpanPointcutConfiguration.class,
  BugTrackTransactionPointcutConfiguration.class
})
@Open
public class BugTrackTracingConfiguration {}
