package com.ciplnew.bugtracking.spring.jakarta.exception;

import com.jakewharton.nopen.annotation.Open;
import org.aopalliance.aop.Advice;
import org.jetbrains.annotations.NotNull;
import org.springframework.aop.Advisor;
import org.springframework.aop.Pointcut;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;

/** Creates advice infrastructure for {@link BugTrackCaptureExceptionParameter}. */
@Configuration(proxyBeanMethods = false)
@Open
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public class BugTrackExceptionParameterAdviceConfiguration {

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advice bugtrackCaptureExceptionParameterAdvice() {
    return new BugTrackCaptureExceptionParameterAdvice();
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advisor bugtrackCaptureExceptionParameterAdvisor(
      final @NotNull @Qualifier("bugtrackCaptureExceptionParameterPointcut") Pointcut
              bugtrackCaptureExceptionParameterPointcut,
      final @NotNull @Qualifier("bugtrackCaptureExceptionParameterAdvice") Advice
              bugtrackCaptureExceptionParameterAdvice) {
    return new DefaultPointcutAdvisor(
        bugtrackCaptureExceptionParameterPointcut, bugtrackCaptureExceptionParameterAdvice);
  }
}
