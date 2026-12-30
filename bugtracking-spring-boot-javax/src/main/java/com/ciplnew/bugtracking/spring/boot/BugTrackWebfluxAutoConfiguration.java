package com.ciplnew.bugtracking.spring.boot;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScope;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.spring.webflux.BugTrackScheduleHook;
import com.ciplnew.bugtracking.spring.webflux.BugTrackWebExceptionHandler;
import com.ciplnew.bugtracking.spring.webflux.BugTrackWebFilter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import reactor.core.scheduler.Schedulers;

/** Configures BugTrack integration for Spring Webflux and Project Reactor. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnBean(IScopes.class)
@ConditionalOnClass(Schedulers.class)
@Open
@ApiStatus.Experimental
public class BugTrackWebfluxAutoConfiguration {
  private static final int BUGTRACK_SPRING_FILTER_PRECEDENCE = Ordered.HIGHEST_PRECEDENCE;

  /** Configures hook that sets correct scopes on the executing thread. */
  @Bean
  public @NotNull ApplicationRunner bugtrackingScheduleHookApplicationRunner() {
    return args -> {
      Schedulers.onScheduleHook("bugtracking", new BugTrackScheduleHook());
    };
  }

  /** Configures a filter that sets up BugTrack {@link IScope} for each request. */
  @Bean
  @Order(BUGTRACK_SPRING_FILTER_PRECEDENCE)
  public @NotNull BugTrackWebFilter bugtrackingWebFilter(final @NotNull IScopes scopes) {
    return new BugTrackWebFilter(scopes);
  }

  /** Configures exception handler that handles unhandled exceptions and sends them to BugTrack. */
  @Bean
  public @NotNull BugTrackWebExceptionHandler bugtrackingWebExceptionHandler(
      final @NotNull IScopes scopes) {
    return new BugTrackWebExceptionHandler(scopes);
  }
}
