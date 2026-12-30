package com.ciplnew.bugtracking.spring.boot.jakarta;

import com.jakewharton.nopen.annotation.Open;
import graphql.GraphQLError;
import com.ciplnew.bugtracking.EventProcessor;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ISpanFactory;
import com.ciplnew.bugtracking.ITransportFactory;
import com.ciplnew.bugtracking.InitPriority;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.quartz.BugTrackJobListener;
import com.ciplnew.bugtracking.spring.boot.jakarta.graphql.BugTrackGraphql22AutoConfiguration;
import com.ciplnew.bugtracking.spring.boot.jakarta.graphql.BugTrackGraphqlAutoConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.ContextTagsEventProcessor;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackExceptionResolver;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackRequestResolver;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackSpringFilter;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackUserFilter;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackUserProvider;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackWebConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.SpringProfilesEventProcessor;
import com.ciplnew.bugtracking.spring.jakarta.SpringSecurityBugTrackUserProvider;
import com.ciplnew.bugtracking.spring.jakarta.cache.BugTrackCacheBeanPostProcessor;
import com.ciplnew.bugtracking.spring.jakarta.checkin.BugTrackCheckInAdvice;
import com.ciplnew.bugtracking.spring.jakarta.checkin.BugTrackCheckInAdviceConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.checkin.BugTrackCheckInPointcutConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.checkin.BugTrackQuartzConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.checkin.BugTrackScheduledCheckInPointcut;
import com.ciplnew.bugtracking.spring.jakarta.exception.BugTrackCaptureExceptionParameterPointcutConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.exception.BugTrackExceptionParameterAdviceConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.kafka.BugTrackKafkaConsumerBeanPostProcessor;
import com.ciplnew.bugtracking.spring.jakarta.kafka.BugTrackKafkaProducerBeanPostProcessor;
import com.ciplnew.bugtracking.spring.jakarta.opentelemetry.BugTrackOpenTelemetryAgentWithoutAutoInitConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.opentelemetry.BugTrackOpenTelemetryNoAgentConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.tracing.CombinedTransactionNameProvider;
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackAdviceConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackSpanPointcutConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTracingFilter;
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTransactionPointcutConfiguration;
import com.ciplnew.bugtracking.spring.jakarta.tracing.SpringMvcTransactionNameProvider;
import com.ciplnew.bugtracking.spring.jakarta.tracing.SpringServletTransactionNameProvider;
import com.ciplnew.bugtracking.spring.jakarta.tracing.TransactionNameProvider;
import com.ciplnew.bugtracking.transport.ITransportGate;
import com.ciplnew.bugtracking.transport.apache.ApacheHttpClientTransportFactory;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.aopalliance.aop.Advice;
import org.aspectj.lang.ProceedingJoinPoint;
import org.jetbrains.annotations.NotNull;
import org.quartz.core.QuartzScheduler;
import org.slf4j.MDC;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.web.client.RestClientAutoConfiguration;
import org.springframework.boot.autoconfigure.web.client.RestTemplateAutoConfiguration;
import org.springframework.boot.autoconfigure.web.reactive.function.client.WebClientAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.info.GitProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Role;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.scheduling.quartz.SchedulerFactoryBean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "bugtrack.enabled", matchIfMissing = true)
@Open
public class BugTrackAutoConfiguration {

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtrack-spring-boot-starter-jakarta", BuildConfig.VERSION_NAME);
  }

  /** Registers general purpose BugTrack related beans. */
  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(BugTrackProperties.class)
  @Open
  static class HubConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "bugtrackOptionsConfiguration")
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public @NotNull BugTrack.OptionsConfiguration<BugTrackOptions> bugtrackOptionsConfiguration(
        final @NotNull ObjectProvider<BugTrackOptions.BeforeSendCallback> beforeSendCallback,
        final @NotNull ObjectProvider<BugTrackOptions.BeforeSendTransactionCallback>
                beforeSendTransactionCallback,
        final @NotNull ObjectProvider<BugTrackOptions.Logs.BeforeSendLogCallback>
                beforeSendLogsCallback,
        final @NotNull ObjectProvider<BugTrackOptions.Metrics.BeforeSendMetricCallback>
                beforeSendMetricCallback,
        final @NotNull ObjectProvider<BugTrackOptions.BeforeBreadcrumbCallback>
                beforeBreadcrumbCallback,
        final @NotNull ObjectProvider<BugTrackOptions.OnDiscardCallback> onDiscardCallback,
        final @NotNull ObjectProvider<BugTrackOptions.TracesSamplerCallback> tracesSamplerCallback,
        final @NotNull List<EventProcessor> eventProcessors,
        final @NotNull List<Integration> integrations,
        final @NotNull ObjectProvider<ITransportGate> transportGate,
        final @NotNull ObjectProvider<ITransportFactory> transportFactory,
        final @NotNull InAppIncludesResolver inAppPackagesResolver) {
      return options -> {
        beforeSendCallback.ifAvailable(options::setBeforeSend);
        beforeSendTransactionCallback.ifAvailable(options::setBeforeSendTransaction);
        beforeSendLogsCallback.ifAvailable(callback -> options.getLogs().setBeforeSend(callback));
        beforeSendMetricCallback.ifAvailable(
            callback -> options.getMetrics().setBeforeSend(callback));
        beforeBreadcrumbCallback.ifAvailable(options::setBeforeBreadcrumb);
        onDiscardCallback.ifAvailable(options::setOnDiscard);
        tracesSamplerCallback.ifAvailable(options::setTracesSampler);
        eventProcessors.forEach(options::addEventProcessor);
        integrations.forEach(options::addIntegration);
        transportGate.ifAvailable(options::setTransportGate);
        transportFactory.ifAvailable(options::setTransportFactory);
        inAppPackagesResolver.resolveInAppIncludes().forEach(options::addInAppInclude);
      };
    }

    @Bean
    public @NotNull InAppIncludesResolver inAppPackagesResolver() {
      return new InAppIncludesResolver();
    }

    @Configuration(proxyBeanMethods = false)
    @Import(BugTrackOpenTelemetryAgentWithoutAutoInitConfiguration.class)
    @Open
    @ConditionalOnProperty(name = "bugtrack.auto-init", havingValue = "false")
    @ConditionalOnClass(name = {"com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker"})
    static class OpenTelemetryAgentWithoutAutoInitConfiguration {}

    @Configuration(proxyBeanMethods = false)
    @Import(BugTrackOpenTelemetryNoAgentConfiguration.class)
    @Open
    @ConditionalOnClass(
        name = {
          "io.opentelemetry.api.OpenTelemetry",
          "com.ciplnew.bugtracking.opentelemetry.BugTrackAutoConfigurationCustomizerProvider"
        })
    @ConditionalOnMissingClass("com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker")
    static class OpenTelemetryNoAgentConfiguration {}

    @Bean
    public @NotNull IScopes bugtrackHub(
        final @NotNull List<BugTrack.OptionsConfiguration<BugTrackOptions>> optionsConfigurations,
        final @NotNull BugTrackProperties options,
        final @NotNull ObjectProvider<ISpanFactory> spanFactory,
        final @NotNull ObjectProvider<GitProperties> gitProperties) {
      optionsConfigurations.forEach(
          optionsConfiguration -> optionsConfiguration.configure(options));
      gitProperties.ifAvailable(git -> {
        if (options.getRelease() == null && options.isUseGitCommitIdAsRelease()) {
          options.setRelease(git.getCommitId());
        }
      });
      spanFactory.ifAvailable(options::setSpanFactory);

      com.ciplnew.bugtracking.appradar.AppRadarConfig.setSdkName(com.ciplnew.bugtracking.appradar.AppRadarConfig.SDK_NAME_SPRING);
      options.setBugTrackClientName(
          BuildConfig.BUGTRACK_SPRING_BOOT_JAKARTA_SDK_NAME + "/" + BuildConfig.VERSION_NAME);
      options.setSdkVersion(createSdkVersion(options));
      options.setInitPriority(InitPriority.LOW);
      addPackageAndIntegrationInfo();
      // Spring Boot sets ignored exceptions in runtime using reflection - where the generic
      // information is lost
      // its technically possible to set non-throwable class to `ignoredExceptionsForType` set
      // here we make sure that only classes that extend throwable are set on this field
      options.getIgnoredExceptionsForType().removeIf(it -> !Throwable.class.isAssignableFrom(it));
      BugTrack.init(options);
      return ScopesAdapter.getInstance();
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(MDC.class)
    @Open
    static class ContextTagsEventProcessorConfiguration {

      @Bean
      public @NotNull ContextTagsEventProcessor contextTagsEventProcessor(
          final @NotNull BugTrackOptions bugtrackOptions) {
        return new ContextTagsEventProcessor(bugtrackOptions);
      }
    }

    @Configuration(proxyBeanMethods = false)
    @Import(BugTrackGraphqlAutoConfiguration.class)
    @Open
    @ConditionalOnClass({
      com.ciplnew.bugtracking.graphql.BugTrackInstrumentation.class,
      DataFetcherExceptionResolverAdapter.class,
      GraphQLError.class
    })
    @ConditionalOnMissingClass({
      "com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation" // avoid duplicate bean
    })
    static class GraphqlConfiguration {}

    @Configuration(proxyBeanMethods = false)
    @Import(BugTrackGraphql22AutoConfiguration.class)
    @Open
    @ConditionalOnClass({
      com.ciplnew.bugtracking.graphql22.BugTrackInstrumentation.class,
      DataFetcherExceptionResolverAdapter.class,
      GraphQLError.class
    })
    static class Graphql22Configuration {}

    @Configuration(proxyBeanMethods = false)
    @Import(BugTrackQuartzConfiguration.class)
    @Open
    @ConditionalOnClass({
      BugTrackJobListener.class,
      QuartzScheduler.class,
      SchedulerFactoryBean.class
    })
    static class QuartzConfiguration {}

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(CacheManager.class)
    @ConditionalOnProperty(name = "bugtrack.enable-cache-tracing", havingValue = "true")
    @Open
    static class BugTrackCacheConfiguration {

      @Bean
      public static @NotNull BugTrackCacheBeanPostProcessor bugtrackCacheBeanPostProcessor() {
        BugTrackIntegrationPackageStorage.getInstance().addIntegration("SpringCache");
        return new BugTrackCacheBeanPostProcessor();
      }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(
        name = {
          "org.springframework.kafka.core.KafkaTemplate",
          "com.ciplnew.bugtracking.kafka.BugTrackKafkaProducer"
        })
    @ConditionalOnProperty(name = "bugtrack.enable-queue-tracing", havingValue = "true")
    @ConditionalOnMissingClass({
      "com.ciplnew.bugtracking.opentelemetry.BugTrackAutoConfigurationCustomizerProvider",
      "com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker"
    })
    @Open
    static class BugTrackKafkaQueueConfiguration {

      @Bean
      public static @NotNull BugTrackKafkaProducerBeanPostProcessor
          bugtrackKafkaProducerBeanPostProcessor() {
        BugTrackIntegrationPackageStorage.getInstance().addIntegration("SpringKafka");
        return new BugTrackKafkaProducerBeanPostProcessor();
      }

      @Bean
      public static @NotNull BugTrackKafkaConsumerBeanPostProcessor
          bugtrackKafkaConsumerBeanPostProcessor() {
        return new BugTrackKafkaConsumerBeanPostProcessor();
      }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(
        name = {
          "okhttp3.OkHttpClient",
          "com.ciplnew.bugtracking.okhttp.BugTrackOkHttpInterceptor",
          "com.ciplnew.bugtracking.okhttp.BugTrackOkHttpEventListener"
        })
    @ConditionalOnProperty(name = "bugtrack.clients.ok-http-enabled", havingValue = "true")
    @ConditionalOnMissingClass("com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker")
    @Open
    static class BugTrackOkHttpConfiguration {

      @Bean
      public static @NotNull BugTrackOkHttpClientBeanPostProcessor
          bugtrackOkHttpClientBeanPostProcessor() {
        return new BugTrackOkHttpClientBeanPostProcessor();
      }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(ProceedingJoinPoint.class)
    @ConditionalOnProperty(
        value = "bugtrack.enable-aot-compatibility",
        havingValue = "false",
        matchIfMissing = true)
    @Import(BugTrackCheckInAdviceConfiguration.class)
    @Open
    static class BugTrackCheckInAspectsConfiguration {
      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingBean(name = "bugtrackCheckInPointcut")
      @Import(BugTrackCheckInPointcutConfiguration.class)
      @Open
      static class BugTrackCheckInPointcutAutoConfiguration {}

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnProperty(name = "bugtrack.monitor-scheduled-tasks", havingValue = "true")
      @Open
      static class BugTrackScheduledCheckInConfiguration {
        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        public @NotNull Advice bugtrackScheduledCheckInAdvice() {
          return new BugTrackCheckInAdvice(ScopesAdapter.getInstance(), true);
        }

        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        public @NotNull Advisor bugtrackScheduledCheckInAdvisor(
            final @NotNull @Qualifier("bugtrackScheduledCheckInAdvice") Advice advice,
            final @NotNull BugTrackProperties bugtrackProperties) {
          return new DefaultPointcutAdvisor(
              new BugTrackScheduledCheckInPointcut(bugtrackProperties.getExcludeScheduledTasks()),
              advice);
        }
      }
    }

    /** Registers beans specific to Spring MVC. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @Import(BugTrackWebConfiguration.class)
    @Open
    static class BugTrackWebMvcConfiguration {

      private static final int BUGTRACK_SPRING_FILTER_PRECEDENCE = Ordered.HIGHEST_PRECEDENCE;

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnClass(SecurityContextHolder.class)
      @Open
      static class BugTrackSecurityConfiguration {

        /**
         * Configures {@link SpringSecurityBugTrackUserProvider} only if Spring Security is on the
         * classpath. Its order is set to be higher than {@link
         * BugTrackWebConfiguration#httpServletRequestBugTrackUserProvider(BugTrackOptions)}
         *
         * @param bugtrackOptions the BugTrack options
         * @return {@link SpringSecurityBugTrackUserProvider}
         */
        @Bean
        @Order(1)
        public @NotNull SpringSecurityBugTrackUserProvider springSecurityBugTrackUserProvider(
            final @NotNull BugTrackOptions bugtrackOptions) {
          return new SpringSecurityBugTrackUserProvider(bugtrackOptions);
        }
      }

      /**
       * Configures {@link BugTrackUserFilter}. By default it runs as the last filter in order to make
       * sure that all potential authentication information is propagated to {@link
       * HttpServletRequest#getUserPrincipal()}. If Spring Security is auto-configured, its order is
       * set to run after Spring Security.
       *
       * @param scopes the BugTrack scopes
       * @param bugtrackProperties the BugTrack properties
       * @param bugtrackUserProvider the user provider
       * @return {@link BugTrackUserFilter} registration bean
       */
      @Bean
      @ConditionalOnBean(BugTrackUserProvider.class)
      public @NotNull FilterRegistrationBean<BugTrackUserFilter> bugtrackUserFilter(
          final @NotNull IScopes scopes,
          final @NotNull BugTrackProperties bugtrackProperties,
          final @NotNull List<BugTrackUserProvider> bugtrackUserProvider) {
        final FilterRegistrationBean<BugTrackUserFilter> filter = new FilterRegistrationBean<>();
        filter.setFilter(new BugTrackUserFilter(scopes, bugtrackUserProvider));
        filter.setOrder(resolveUserFilterOrder(bugtrackProperties));
        return filter;
      }

      private @NotNull Integer resolveUserFilterOrder(
          final @NotNull BugTrackProperties bugtrackProperties) {
        return Optional.ofNullable(bugtrackProperties.getUserFilterOrder())
            .orElse(Ordered.LOWEST_PRECEDENCE);
      }

      @Bean
      public @NotNull BugTrackRequestResolver bugtrackRequestResolver(final @NotNull IScopes scopes) {
        return new BugTrackRequestResolver(scopes);
      }

      @Bean
      @ConditionalOnMissingBean(name = "bugtrackSpringFilter")
      public @NotNull FilterRegistrationBean<BugTrackSpringFilter> bugtrackSpringFilter(
          final @NotNull IScopes scopes,
          final @NotNull BugTrackRequestResolver requestResolver,
          final @NotNull TransactionNameProvider transactionNameProvider) {
        FilterRegistrationBean<BugTrackSpringFilter> filter =
            new FilterRegistrationBean<>(
                new BugTrackSpringFilter(scopes, requestResolver, transactionNameProvider));
        filter.setOrder(BUGTRACK_SPRING_FILTER_PRECEDENCE);
        return filter;
      }

      @Bean
      @ConditionalOnMissingBean(name = "bugtrackTracingFilter")
      public FilterRegistrationBean<BugTrackTracingFilter> bugtrackTracingFilter(
          final @NotNull IScopes scopes,
          final @NotNull TransactionNameProvider transactionNameProvider,
          final @NotNull BugTrackProperties bugtrackProperties) {
        FilterRegistrationBean<BugTrackTracingFilter> filter =
            new FilterRegistrationBean<>(
                new BugTrackTracingFilter(
                    scopes,
                    transactionNameProvider,
                    bugtrackProperties.isKeepTransactionsOpenForAsyncResponses()));
        filter.setOrder(BUGTRACK_SPRING_FILTER_PRECEDENCE + 1); // must run after BugTrackSpringFilter
        return filter;
      }

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnClass(HandlerExceptionResolver.class)
      @Open
      static class BugTrackMvcModeConfig {

        @Bean
        @ConditionalOnMissingBean
        public @NotNull BugTrackExceptionResolver bugtrackExceptionResolver(
            final @NotNull IScopes scopes,
            final @NotNull TransactionNameProvider transactionNameProvider,
            final @NotNull BugTrackProperties options) {
          return new BugTrackExceptionResolver(
              scopes, transactionNameProvider, options.getExceptionResolverOrder());
        }

        @Bean
        @ConditionalOnMissingBean(TransactionNameProvider.class)
        public @NotNull TransactionNameProvider transactionNameProvider() {
          return new CombinedTransactionNameProvider(
              Arrays.asList(
                  new SpringMvcTransactionNameProvider(),
                  new SpringServletTransactionNameProvider()));
        }
      }

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingClass("org.springframework.web.servlet.HandlerExceptionResolver")
      @Open
      static class BugTrackServletModeConfig {

        @Bean
        @ConditionalOnMissingBean(TransactionNameProvider.class)
        public @NotNull TransactionNameProvider transactionNameProvider() {
          return new SpringServletTransactionNameProvider();
        }
      }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(ProceedingJoinPoint.class)
    @ConditionalOnProperty(
        value = "bugtrack.enable-aot-compatibility",
        havingValue = "false",
        matchIfMissing = true)
    @Import(BugTrackExceptionParameterAdviceConfiguration.class)
    @Open
    static class BugTrackErrorAspectsConfiguration {
      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingBean(name = "bugtrackCaptureExceptionParameterPointcut")
      @Import(BugTrackCaptureExceptionParameterPointcutConfiguration.class)
      @Open
      static class BugTrackCaptureExceptionParameterPointcutAutoConfiguration {}
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(
        value = "bugtrack.enable-aot-compatibility",
        havingValue = "false",
        matchIfMissing = true)
    @Conditional(BugTrackTracingCondition.class)
    @ConditionalOnClass(ProceedingJoinPoint.class)
    @Import(BugTrackAdviceConfiguration.class)
    @Open
    static class BugTrackPerformanceAspectsConfiguration {

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingBean(name = "bugtrackTransactionPointcut")
      @Import(BugTrackTransactionPointcutConfiguration.class)
      @Open
      static class BugTrackTransactionPointcutAutoConfiguration {}

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingBean(name = "bugtrackSpanPointcut")
      @Import(BugTrackSpanPointcutConfiguration.class)
      @Open
      static class BugTrackSpanPointcutAutoConfiguration {}
    }

    @Configuration(proxyBeanMethods = false)
    @AutoConfigureBefore(RestTemplateAutoConfiguration.class)
    @ConditionalOnClass(RestTemplate.class)
    @Open
    static class BugTrackPerformanceRestTemplateConfiguration {
      @Bean
      public BugTrackSpanRestTemplateCustomizer bugtrackSpanRestTemplateCustomizer(IScopes scopes) {
        return new BugTrackSpanRestTemplateCustomizer(scopes);
      }
    }

    @Configuration(proxyBeanMethods = false)
    @AutoConfigureBefore(RestClientAutoConfiguration.class)
    @ConditionalOnClass(RestClient.class)
    @Open
    static class BugTrackSpanRestClientConfiguration {
      @Bean
      public BugTrackSpanRestClientCustomizer bugtrackSpanRestClientCustomizer(IScopes scopes) {
        return new BugTrackSpanRestClientCustomizer(scopes);
      }
    }

    @Configuration(proxyBeanMethods = false)
    @AutoConfigureBefore(WebClientAutoConfiguration.class)
    @ConditionalOnClass(WebClient.class)
    @Open
    static class BugTrackPerformanceWebClientConfiguration {
      @Bean
      public BugTrackSpanWebClientCustomizer bugtrackSpanWebClientCustomizer(IScopes scopes) {
        return new BugTrackSpanWebClientCustomizer(scopes);
      }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnMissingBean(ITransportFactory.class)
    @ConditionalOnClass(ApacheHttpClientTransportFactory.class)
    @Open
    static class ApacheHttpClientTransportFactoryAutoconfiguration {

      @Bean
      public @NotNull ApacheHttpClientTransportFactory apacheHttpClientTransportFactory() {
        return new ApacheHttpClientTransportFactory();
      }
    }

    private static @NotNull SdkVersion createSdkVersion(
        final @NotNull BugTrackOptions bugtrackOptions) {
      SdkVersion sdkVersion = bugtrackOptions.getSdkVersion();

      final String name = BuildConfig.BUGTRACK_SPRING_BOOT_JAKARTA_SDK_NAME;
      final String version = BuildConfig.VERSION_NAME;
      sdkVersion = SdkVersion.updateSdkVersion(sdkVersion, name, version);

      return sdkVersion;
    }

    private static void addPackageAndIntegrationInfo() {
      BugTrackIntegrationPackageStorage.getInstance().addIntegration("SpringBoot3");
    }
  }

  static final class BugTrackTracingCondition extends AnyNestedCondition {

    public BugTrackTracingCondition() {
      super(ConfigurationPhase.REGISTER_BEAN);
    }

    @ConditionalOnProperty(name = "bugtrack.traces-sample-rate")
    @SuppressWarnings("UnusedNestedClass")
    private static class BugTrackTracesSampleRateCondition {}

    @ConditionalOnBean(BugTrackOptions.TracesSamplerCallback.class)
    @SuppressWarnings("UnusedNestedClass")
    private static class BugTrackTracesSamplerBeanCondition {}
  }

  @Configuration(proxyBeanMethods = false)
  @Open
  static class SpringProfilesEventProcessorConfiguration {
    @Bean
    public @NotNull SpringProfilesEventProcessor springProfilesEventProcessor(
        final Environment environment) {
      return new SpringProfilesEventProcessor(environment);
    }
  }
}
