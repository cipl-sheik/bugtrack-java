package com.ciplnew.bugtracking.spring.jakarta.exception;

import com.jakewharton.nopen.annotation.Open;
import org.jetbrains.annotations.NotNull;
import org.springframework.aop.Pointcut;
import org.springframework.aop.support.ComposablePointcut;
import org.springframework.aop.support.annotation.AnnotationClassFilter;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;

/** AOP pointcut configuration for {@link BugTrackCaptureExceptionParameter}. */
@Configuration(proxyBeanMethods = false)
@Open
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public class BugTrackCaptureExceptionParameterPointcutConfiguration {

  /**
   * Pointcut around which spans are created.
   *
   * @return pointcut used by {@link BugTrackCaptureExceptionParameterAdvice}.
   */
  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Pointcut bugtrackCaptureExceptionParameterPointcut() {
    return new ComposablePointcut(
            new AnnotationClassFilter(BugTrackCaptureExceptionParameter.class, true))
        .union(new AnnotationMatchingPointcut(null, BugTrackCaptureExceptionParameter.class));
  }
}
