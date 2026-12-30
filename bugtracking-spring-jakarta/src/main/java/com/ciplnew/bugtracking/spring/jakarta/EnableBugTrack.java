package com.ciplnew.bugtracking.spring.jakarta;

import com.ciplnew.bugtracking.BugTrackOptions;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.Import;

/**
 * Enables BugTrack error handling capabilities.
 *
 * <ul>
 *   <li>creates bean of type {@link com.ciplnew.bugtracking.BugTrackOptions}
 *   <li>registers {@link com.ciplnew.bugtracking.IScopes} for sending BugTrack events
 *   <li>registers {@link BugTrackExceptionResolver} to send BugTrack event for any uncaught exception
 *       in Spring MVC flow.
 * </ul>
 */
@Retention(RetentionPolicy.RUNTIME)
@Import({BugTrackHubRegistrar.class, BugTrackInitBeanPostProcessor.class, BugTrackWebConfiguration.class})
@Target(ElementType.TYPE)
public @interface EnableBugTrack {

  /**
   * The DSN tells the SDK where to send the events to. If this value is not provided, the SDK will
   * just not send any events.
   *
   * @return the BugTrack DSN
   */
  String dsn() default "";

  /**
   * Whether to send personal identifiable information along with events.
   *
   * @return true if send default PII or false otherwise.
   */
  boolean sendDefaultPii() default false;

  /**
   * Determines whether all web exceptions are reported or only uncaught exceptions.
   *
   * @return the order to use for {@link BugTrackExceptionResolver}
   */
  int exceptionResolverOrder() default 1;

  /**
   * Controls the size of the request body to extract if any. No truncation is done by the SDK. If
   * the request body is larger than the accepted size, nothing is sent.
   */
  BugTrackOptions.RequestSize maxRequestBodySize() default BugTrackOptions.RequestSize.NONE;
}
