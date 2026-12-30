package com.ciplnew.bugtracking.spring7.checkin;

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

@Configuration(proxyBeanMethods = false)
@Open
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public class BugTrackCheckInAdviceConfiguration {

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advice bugtrackingCheckInAdvice() {
    return new BugTrackCheckInAdvice();
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advisor bugtrackingCheckInAdvisor(
      final @NotNull @Qualifier("bugtrackingCheckInPointcut") Pointcut bugtrackingCheckInPointcut,
      final @NotNull @Qualifier("bugtrackingCheckInAdvice") Advice bugtrackingCheckInAdvice) {
    return new DefaultPointcutAdvisor(bugtrackingCheckInPointcut, bugtrackingCheckInAdvice);
  }
}
