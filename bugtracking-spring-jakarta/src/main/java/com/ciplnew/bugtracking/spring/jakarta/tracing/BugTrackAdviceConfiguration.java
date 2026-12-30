package com.ciplnew.bugtracking.spring.jakarta.tracing;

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

/** Creates advice infrastructure for {@link BugTrackSpan} and {@link BugTrackTransaction}. */
@Configuration(proxyBeanMethods = false)
@Open
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
public class BugTrackAdviceConfiguration {

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advice bugtrackTransactionAdvice() {
    return new BugTrackTransactionAdvice();
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advisor bugtrackTransactionAdvisor(
      final @NotNull @Qualifier("bugtrackTransactionPointcut") Pointcut bugtrackTransactionPointcut,
      final @NotNull @Qualifier("bugtrackTransactionAdvice") Advice bugtrackTransactionAdvice) {
    return new DefaultPointcutAdvisor(bugtrackTransactionPointcut, bugtrackTransactionAdvice);
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advice bugtrackSpanAdvice() {
    return new BugTrackSpanAdvice();
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advisor bugtrackSpanAdvisor(
      final @NotNull @Qualifier("bugtrackSpanPointcut") Pointcut bugtrackSpanPointcut,
      final @NotNull @Qualifier("bugtrackSpanAdvice") Advice bugtrackSpanAdvice) {
    return new DefaultPointcutAdvisor(bugtrackSpanPointcut, bugtrackSpanAdvice);
  }
}
