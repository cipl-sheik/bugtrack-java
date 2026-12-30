package com.ciplnew.bugtracking.spring.boot.jakarta.graphql;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.graphql.BugTrackGraphqlInstrumentation;
import com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation;
import com.ciplnew.bugtracking.spring.boot.jakarta.BugTrackProperties;
import com.ciplnew.bugtracking.spring.jakarta.graphql.BugTrackDataFetcherExceptionResolverAdapter;
import com.ciplnew.bugtracking.spring.jakarta.graphql.BugTrackGraphqlBeanPostProcessor;
import com.ciplnew.bugtracking.spring.jakarta.graphql.BugTrackSpringSubscriptionHandler;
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

  @Bean(name = "bugtrackInstrumentation")
  @ConditionalOnMissingBean(name = "bugtrackInstrumentation")
  @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
  public BugTrackInstrumentation bugtrackInstrumentationWebMvc(
      final @NotNull BugTrackProperties bugtrackProperties,
      final @NotNull ObjectProvider<BugTrackGraphqlInstrumentation.BeforeSpanCallback>
              beforeSpanCallback) {
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("Spring6GraphQLWebMVC");
    return createInstrumentation(bugtrackProperties, beforeSpanCallback, false);
  }

  @Bean(name = "bugtrackInstrumentation")
  @ConditionalOnMissingBean(name = "bugtrackInstrumentation")
  @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
  public BugTrackInstrumentation bugtrackInstrumentationWebflux(
      final @NotNull BugTrackProperties bugtrackProperties,
      final @NotNull ObjectProvider<BugTrackGraphqlInstrumentation.BeforeSpanCallback>
              beforeSpanCallback) {
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("Spring6GraphQLWebFlux");
    return createInstrumentation(bugtrackProperties, beforeSpanCallback, true);
  }

  /**
   * We're not setting defaultDataFetcherExceptionHandler here on purpose and instead use the
   * resolver adapter below. This way Springs handler can still forward to other resolver adapters.
   */
  private BugTrackInstrumentation createInstrumentation(
      final @NotNull BugTrackProperties bugtrackProperties,
      final @NotNull ObjectProvider<BugTrackGraphqlInstrumentation.BeforeSpanCallback>
              beforeSpanCallback,
      final boolean captureRequestBody) {
    return new BugTrackInstrumentation(
        beforeSpanCallback.getIfAvailable(),
        new BugTrackSpringSubscriptionHandler(),
        captureRequestBody,
        bugtrackProperties.getGraphql().getIgnoredErrorTypes(),
        bugtrackProperties.getGraphql().isEnableSpecificationErrorTypeFiltering());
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
