package com.ciplnew.bugtracking.spring7.tracing;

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
  public @NotNull Advice bugtrackingTransactionAdvice() {
    return new BugTrackTransactionAdvice();
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advisor bugtrackingTransactionAdvisor(
      final @NotNull @Qualifier("bugtrackingTransactionPointcut") Pointcut bugtrackingTransactionPointcut,
      final @NotNull @Qualifier("bugtrackingTransactionAdvice") Advice bugtrackingTransactionAdvice) {
    return new DefaultPointcutAdvisor(bugtrackingTransactionPointcut, bugtrackingTransactionAdvice);
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advice bugtrackingSpanAdvice() {
    return new BugTrackSpanAdvice();
  }

  @Bean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @NotNull Advisor bugtrackingSpanAdvisor(
      final @NotNull @Qualifier("bugtrackingSpanPointcut") Pointcut bugtrackingSpanPointcut,
      final @NotNull @Qualifier("bugtrackingSpanAdvice") Advice bugtrackingSpanAdvice) {
    return new DefaultPointcutAdvisor(bugtrackingSpanPointcut, bugtrackingSpanAdvice);
  }
}
