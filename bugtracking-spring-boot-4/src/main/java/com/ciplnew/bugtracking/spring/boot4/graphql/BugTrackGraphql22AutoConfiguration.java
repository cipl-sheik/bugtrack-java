package com.ciplnew.bugtracking.spring.boot4.graphql;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.graphql.BugTrackGraphqlInstrumentation;
import com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation;
import com.ciplnew.bugtracking.spring.boot4.BugTrackProperties;
import com.ciplnew.bugtracking.spring7.graphql.BugTrackDataFetcherExceptionResolverAdapter;
import com.ciplnew.bugtracking.spring7.graphql.BugTrackGraphqlBeanPostProcessor;
import com.ciplnew.bugtracking.spring7.graphql.BugTrackSpringSubscriptionHandler;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

@Configuration(proxyBeanMethods = false)
@Open
public class BugTrackGraphql22AutoConfiguration {

  @Bean(name = "bugtrackingInstrumentation")
  @ConditionalOnMissingBean(name = "bugtrackingInstrumentation")
  @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
  public BugTrackInstrumentation bugtrackingInstrumentationWebMvc(
      final @NotNull BugTrackProperties bugtrackingProperties,
      final @NotNull ObjectProvider<BugTrackGraphqlInstrumentation.BeforeSpanCallback>
              beforeSpanCallback) {
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("Spring7GraphQLWebMVC");
    return createInstrumentation(bugtrackingProperties, beforeSpanCallback, false);
  }

  @Bean(name = "bugtrackingInstrumentation")
  @ConditionalOnMissingBean(name = "bugtrackingInstrumentation")
  @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
  public BugTrackInstrumentation bugtrackingInstrumentationWebflux(
      final @NotNull BugTrackProperties bugtrackingProperties,
      final @NotNull ObjectProvider<BugTrackGraphqlInstrumentation.BeforeSpanCallback>
              beforeSpanCallback) {
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("Spring7GraphQLWebFlux");
    return createInstrumentation(bugtrackingProperties, beforeSpanCallback, true);
  }

  /**
   * We're not setting defaultDataFetcherExceptionHandler here on purpose and instead use the
   * resolver adapter below. This way Springs handler can still forward to other resolver adapters.
   */
  private BugTrackInstrumentation createInstrumentation(
      final @NotNull BugTrackProperties bugtrackingProperties,
      final @NotNull ObjectProvider<BugTrackGraphqlInstrumentation.BeforeSpanCallback>
              beforeSpanCallback,
      final boolean captureRequestBody) {
    return new BugTrackInstrumentation(
        beforeSpanCallback.getIfAvailable(),
        new BugTrackSpringSubscriptionHandler(),
        captureRequestBody,
        bugtrackingProperties.getGraphql().getIgnoredErrorTypes(),
        bugtrackingProperties.getGraphql().isEnableSpecificationErrorTypeFiltering());
  }

  @Bean
  @Order(Ordered.HIGHEST_PRECEDENCE)
  public BugTrackDataFetcherExceptionResolverAdapter exceptionResolverAdapter() {
    return new BugTrackDataFetcherExceptionResolverAdapter();
  }

  @Bean
  public static BugTrackGraphqlBeanPostProcessor graphqlBeanPostProcessor() {
    return new BugTrackGraphqlBeanPostProcessor();
  }
}
