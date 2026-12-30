package com.ciplnew.bugtracking.spring.boot.jakarta;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScope;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.spring.jakarta.webflux.BugTrackScheduleHook;
import com.ciplnew.bugtracking.spring.jakarta.webflux.BugTrackWebExceptionHandler;
import com.ciplnew.bugtracking.spring.jakarta.webflux.BugTrackWebFilter;
import com.ciplnew.bugtracking.spring.jakarta.webflux.BugTrackWebFilterWithThreadLocalAccessor;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.AllNestedConditions;
import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import reactor.core.publisher.Hooks;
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

  @Configuration(proxyBeanMethods = false)
  @Conditional(BugTrackThreadLocalAccessorCondition.class)
  @Open
  static class BugTrackWebfluxFilterThreadLocalAccessorConfiguration {

    /**
     * Configures a filter that sets up BugTrack {@link IScope} for each request.
     *
     * <p>Makes use of newer reactor-core and context-propagation library feature
     * ThreadLocalAccessor to propagate the BugTrack scopes.
     */
    @Bean
    @Order(BUGTRACK_SPRING_FILTER_PRECEDENCE)
    public @NotNull BugTrackWebFilterWithThreadLocalAccessor bugtrackWebFilterWithContextPropagation(
        final @NotNull IScopes scopes) {
      Hooks.enableAutomaticContextPropagation();
      return new BugTrackWebFilterWithThreadLocalAccessor(scopes);
    }
  }

  @Configuration(proxyBeanMethods = false)
  @Conditional(BugTrackLegacyFilterConfigurationCondition.class)
  @Open
  static class BugTrackWebfluxFilterConfiguration {

    /** Configures hook that sets correct scopes on the executing thread. */
    @Bean
    public @NotNull ApplicationRunner bugtrackScheduleHookApplicationRunner() {
      return args -> {
        Schedulers.onScheduleHook("bugtrack", new BugTrackScheduleHook());
      };
    }

    /** Configures a filter that sets up BugTrack {@link IScope} for each request. */
    @Bean
    @Order(BUGTRACK_SPRING_FILTER_PRECEDENCE)
    public @NotNull BugTrackWebFilter bugtrackWebFilter(final @NotNull IScopes scopes) {
      return new BugTrackWebFilter(scopes);
    }
  }

  /** Configures exception handler that handles unhandled exceptions and sends them to BugTrack. */
  @Bean
  public @NotNull BugTrackWebExceptionHandler bugtrackWebExceptionHandler(
      final @NotNull IScopes scopes) {
    return new BugTrackWebExceptionHandler(scopes);
  }

  static final class BugTrackLegacyFilterConfigurationCondition extends AnyNestedCondition {

    public BugTrackLegacyFilterConfigurationCondition() {
      super(ConfigurationPhase.REGISTER_BEAN);
    }

    @ConditionalOnProperty(
        name = "bugtrack.reactive.thread-local-accessor-enabled",
        havingValue = "false")
    @SuppressWarnings("UnusedNestedClass")
    private static class BugTrackDisableThreadLocalAccessorCondition {}

    @ConditionalOnMissingClass("io.micrometer.context.ThreadLocalAccessor")
    @SuppressWarnings("UnusedNestedClass")
    private static class ThreadLocalAccessorClassCondition {}
  }

  static final class BugTrackThreadLocalAccessorCondition extends AllNestedConditions {

    public BugTrackThreadLocalAccessorCondition() {
      super(ConfigurationPhase.REGISTER_BEAN);
    }

    @ConditionalOnProperty(
        name = "bugtrack.reactive.thread-local-accessor-enabled",
        havingValue = "true",
        matchIfMissing = true)
    @SuppressWarnings("UnusedNestedClass")
    private static class BugTrackEnableThreadLocalAccessorCondition {}

    @ConditionalOnClass(io.micrometer.context.ThreadLocalAccessor.class)
    @SuppressWarnings("UnusedNestedClass")
    private static class ThreadLocalAccessorClassCondition {}
  }
}
