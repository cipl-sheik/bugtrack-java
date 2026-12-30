package com.ciplnew.bugtracking.spring.jakarta.exception;

import com.jakewharton.nopen.annotation.Open;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Provides infrastructure beans for capturing exceptions passed to bean methods annotated with
 * {@link BugTrackCaptureExceptionParameter}.
 */
@Configuration
@Import({
  BugTrackExceptionParameterAdviceConfiguration.class,
  BugTrackCaptureExceptionParameterPointcutConfiguration.class
})
@Open
public class BugTrackCaptureExceptionParameterConfiguration {}
