package com.ciplnew.bugtracking.spring.boot;

import com.jakewharton.nopen.annotation.Open;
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
import com.ciplnew.bugtracking.spring.ContextTagsEventProcessor;
import com.ciplnew.bugtracking.spring.BugTrackExceptionResolver;
import com.ciplnew.bugtracking.spring.BugTrackRequestResolver;
import com.ciplnew.bugtracking.spring.BugTrackSpringFilter;
import com.ciplnew.bugtracking.spring.BugTrackUserFilter;
import com.ciplnew.bugtracking.spring.BugTrackUserProvider;
import com.ciplnew.bugtracking.spring.BugTrackWebConfiguration;
import com.ciplnew.bugtracking.spring.SpringProfilesEventProcessor;
import com.ciplnew.bugtracking.spring.SpringSecurityBugTrackUserProvider;
import com.ciplnew.bugtracking.spring.boot.graphql.BugTrackGraphqlAutoConfiguration;
import com.ciplnew.bugtracking.spring.cache.BugTrackCacheBeanPostProcessor;
import com.ciplnew.bugtracking.spring.checkin.BugTrackCheckInAdvice;
import com.ciplnew.bugtracking.spring.checkin.BugTrackCheckInAdviceConfiguration;
import com.ciplnew.bugtracking.spring.checkin.BugTrackCheckInPointcutConfiguration;
import com.ciplnew.bugtracking.spring.checkin.BugTrackQuartzConfiguration;
import com.ciplnew.bugtracking.spring.checkin.BugTrackScheduledCheckInPointcut;
import com.ciplnew.bugtracking.spring.exception.BugTrackCaptureExceptionParameterPointcutConfiguration;
import com.ciplnew.bugtracking.spring.exception.BugTrackExceptionParameterAdviceConfiguration;
import com.ciplnew.bugtracking.spring.kafka.BugTrackKafkaConsumerBeanPostProcessor;
import com.ciplnew.bugtracking.spring.kafka.BugTrackKafkaProducerBeanPostProcessor;
import com.ciplnew.bugtracking.spring.opentelemetry.BugTrackOpenTelemetryAgentWithoutAutoInitConfiguration;
import com.ciplnew.bugtracking.spring.opentelemetry.BugTrackOpenTelemetryNoAgentConfiguration;
import com.ciplnew.bugtracking.spring.tracing.CombinedTransactionNameProvider;
import com.ciplnew.bugtracking.spring.tracing.BugTrackAdviceConfiguration;
import com.ciplnew.bugtracking.spring.tracing.BugTrackSpanPointcutConfiguration;
import com.ciplnew.bugtracking.spring.tracing.BugTrackTracingFilter;
import com.ciplnew.bugtracking.spring.tracing.BugTrackTransactionPointcutConfiguration;
import com.ciplnew.bugtracking.spring.tracing.SpringMvcTransactionNameProvider;
import com.ciplnew.bugtracking.spring.tracing.SpringServletTransactionNameProvider;
import com.ciplnew.bugtracking.spring.tracing.TransactionNameProvider;
import com.ciplnew.bugtracking.transport.ITransportGate;
import com.ciplnew.bugtracking.transport.apache.ApacheHttpClientTransportFactory;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javax.servlet.http.HttpServletRequest;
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
import org.springframework.scheduling.quartz.SchedulerFactoryBean;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "bugtracking.dsn")
@Open
public class BugTrackAutoConfiguration {

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-spring-boot-starter", BuildConfig.VERSION_NAME);
  }

  /** Registers general purpose BugTrack related beans. */
  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(BugTrackProperties.class)
  @Open
  static class HubConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "bugtrackingOptionsConfiguration")
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public @NotNull BugTrack.OptionsConfiguration<BugTrackOptions> bugtrackingOptionsConfiguration(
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
    @ConditionalOnProperty(name = "bugtracking.auto-init", havingValue = "false")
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
    public @NotNull IScopes bugtrackingHub(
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

      options.setBugTrackClientName(
          BuildConfig.BUGTRACK_SPRING_BOOT_SDK_NAME + "/" + BuildConfig.VERSION_NAME);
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
          final @NotNull BugTrackOptions bugtrackingOptions) {
        return new ContextTagsEventProcessor(bugtrackingOptions);
      }
    }

    @Configuration(proxyBeanMethods = false)
    @Import(BugTrackGraphqlAutoConfiguration.class)
    @Open
    @ConditionalOnClass(
        name = {
          "com.ciplnew.bugtracking.graphql.BugTrackGraphqlExceptionHandler",
          "org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter",
          "graphql.GraphQLError"
        })
    static class GraphqlConfiguration {}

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
    @ConditionalOnProperty(name = "bugtracking.enable-cache-tracing", havingValue = "true")
    @Open
    static class BugTrackCacheConfiguration {

      @Bean
      public static @NotNull BugTrackCacheBeanPostProcessor bugtrackingCacheBeanPostProcessor() {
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
    @ConditionalOnProperty(name = "bugtracking.enable-queue-tracing", havingValue = "true")
    @ConditionalOnMissingClass({
      "com.ciplnew.bugtracking.opentelemetry.BugTrackAutoConfigurationCustomizerProvider",
      "com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker"
    })
    @Open
    static class BugTrackKafkaQueueConfiguration {

      @Bean
      public static @NotNull BugTrackKafkaProducerBeanPostProcessor
          bugtrackingKafkaProducerBeanPostProcessor() {
        BugTrackIntegrationPackageStorage.getInstance().addIntegration("SpringKafka");
        return new BugTrackKafkaProducerBeanPostProcessor();
      }

      @Bean
      public static @NotNull BugTrackKafkaConsumerBeanPostProcessor
          bugtrackingKafkaConsumerBeanPostProcessor() {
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
    @ConditionalOnProperty(name = "bugtracking.clients.ok-http-enabled", havingValue = "true")
    @ConditionalOnMissingClass("com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker")
    @Open
    static class BugTrackOkHttpConfiguration {

      @Bean
      public static @NotNull BugTrackOkHttpClientBeanPostProcessor
          bugtrackingOkHttpClientBeanPostProcessor() {
        return new BugTrackOkHttpClientBeanPostProcessor();
      }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(ProceedingJoinPoint.class)
    @ConditionalOnProperty(
        value = "bugtracking.enable-aot-compatibility",
        havingValue = "false",
        matchIfMissing = true)
    @Import(BugTrackCheckInAdviceConfiguration.class)
    @Open
    static class BugTrackCheckInAspectsConfiguration {
      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingBean(name = "bugtrackingCheckInPointcut")
      @Import(BugTrackCheckInPointcutConfiguration.class)
      @Open
      static class BugTrackCheckInPointcutAutoConfiguration {}

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnProperty(name = "bugtracking.monitor-scheduled-tasks", havingValue = "true")
      @Open
      static class BugTrackScheduledCheckInConfiguration {
        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        public @NotNull Advice bugtrackingScheduledCheckInAdvice() {
          return new BugTrackCheckInAdvice(ScopesAdapter.getInstance(), true);
        }

        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        public @NotNull Advisor bugtrackingScheduledCheckInAdvisor(
            final @NotNull @Qualifier("bugtrackingScheduledCheckInAdvice") Advice advice,
            final @NotNull BugTrackProperties bugtrackingProperties) {
          return new DefaultPointcutAdvisor(
              new BugTrackScheduledCheckInPointcut(bugtrackingProperties.getExcludeScheduledTasks()),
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
         * @param bugtrackingOptions the BugTrack options
         * @return {@link SpringSecurityBugTrackUserProvider}
         */
        @Bean
        @Order(1)
        public @NotNull SpringSecurityBugTrackUserProvider springSecurityBugTrackUserProvider(
            final @NotNull BugTrackOptions bugtrackingOptions) {
          return new SpringSecurityBugTrackUserProvider(bugtrackingOptions);
        }
      }

      /**
       * Configures {@link BugTrackUserFilter}. By default it runs as the last filter in order to make
       * sure that all potential authentication information is propagated to {@link
       * HttpServletRequest#getUserPrincipal()}. If Spring Security is auto-configured, its order is
       * set to run after Spring Security.
       *
       * @param scopes the BugTrack scopes
       * @param bugtrackingProperties the BugTrack properties
       * @param bugtrackingUserProvider the user provider
       * @return {@link BugTrackUserFilter} registration bean
       */
      @Bean
      @ConditionalOnBean(BugTrackUserProvider.class)
      public @NotNull FilterRegistrationBean<BugTrackUserFilter> bugtrackingUserFilter(
          final @NotNull IScopes scopes,
          final @NotNull BugTrackProperties bugtrackingProperties,
          final @NotNull List<BugTrackUserProvider> bugtrackingUserProvider) {
        final FilterRegistrationBean<BugTrackUserFilter> filter = new FilterRegistrationBean<>();
        filter.setFilter(new BugTrackUserFilter(scopes, bugtrackingUserProvider));
        filter.setOrder(resolveUserFilterOrder(bugtrackingProperties));
        return filter;
      }

      private @NotNull Integer resolveUserFilterOrder(
          final @NotNull BugTrackProperties bugtrackingProperties) {
        return Optional.ofNullable(bugtrackingProperties.getUserFilterOrder())
            .orElse(Ordered.LOWEST_PRECEDENCE);
      }

      @Bean
      public @NotNull BugTrackRequestResolver bugtrackingRequestResolver(final @NotNull IScopes scopes) {
        return new BugTrackRequestResolver(scopes);
      }

      @Bean
      @ConditionalOnMissingBean(name = "bugtrackingSpringFilter")
      public @NotNull FilterRegistrationBean<BugTrackSpringFilter> bugtrackingSpringFilter(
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
      @ConditionalOnMissingBean(name = "bugtrackingTracingFilter")
      public FilterRegistrationBean<BugTrackTracingFilter> bugtrackingTracingFilter(
          final @NotNull IScopes scopes,
          final @NotNull TransactionNameProvider transactionNameProvider,
          final @NotNull BugTrackProperties bugtrackingProperties) {
        FilterRegistrationBean<BugTrackTracingFilter> filter =
            new FilterRegistrationBean<>(
                new BugTrackTracingFilter(
                    scopes,
                    transactionNameProvider,
                    bugtrackingProperties.isKeepTransactionsOpenForAsyncResponses()));
        filter.setOrder(BUGTRACK_SPRING_FILTER_PRECEDENCE + 1); // must run after BugTrackSpringFilter
        return filter;
      }

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnClass(HandlerExceptionResolver.class)
      @Open
      static class BugTrackMvcModeConfig {

        @Bean
        @ConditionalOnMissingBean
        public @NotNull BugTrackExceptionResolver bugtrackingExceptionResolver(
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
        value = "bugtracking.enable-aot-compatibility",
        havingValue = "false",
        matchIfMissing = true)
    @Import(BugTrackExceptionParameterAdviceConfiguration.class)
    @Open
    static class BugTrackErrorAspectsConfiguration {
      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingBean(name = "bugtrackingCaptureExceptionParameterPointcut")
      @Import(BugTrackCaptureExceptionParameterPointcutConfiguration.class)
      @Open
      static class BugTrackCaptureExceptionParameterPointcutAutoConfiguration {}
    }

    @Configuration(proxyBeanMethods = false)
    @Conditional(BugTrackTracingCondition.class)
    @ConditionalOnClass(ProceedingJoinPoint.class)
    @Import(BugTrackAdviceConfiguration.class)
    @Open
    static class BugTrackPerformanceAspectsConfiguration {

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingBean(name = "bugtrackingTransactionPointcut")
      @Import(BugTrackTransactionPointcutConfiguration.class)
      @Open
      static class BugTrackTransactionPointcutAutoConfiguration {}

      @Configuration(proxyBeanMethods = false)
      @ConditionalOnMissingBean(name = "bugtrackingSpanPointcut")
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
      public BugTrackSpanRestTemplateCustomizer bugtrackingSpanRestTemplateCustomizer(IScopes scopes) {
        return new BugTrackSpanRestTemplateCustomizer(scopes);
      }
    }

    @Configuration(proxyBeanMethods = false)
    @AutoConfigureBefore(WebClientAutoConfiguration.class)
    @ConditionalOnClass(WebClient.class)
    @Open
    static class BugTrackPerformanceWebClientConfiguration {
      @Bean
      public BugTrackSpanWebClientCustomizer bugtrackingSpanWebClientCustomizer(IScopes scopes) {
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
        final @NotNull BugTrackOptions bugtrackingOptions) {
      SdkVersion sdkVersion = bugtrackingOptions.getSdkVersion();

      final String name = BuildConfig.BUGTRACK_SPRING_BOOT_SDK_NAME;
      final String version = BuildConfig.VERSION_NAME;
      sdkVersion = SdkVersion.updateSdkVersion(sdkVersion, name, version);

      return sdkVersion;
    }

    private static void addPackageAndIntegrationInfo() {
      BugTrackIntegrationPackageStorage.getInstance().addIntegration("SpringBoot");
    }
  }

  static final class BugTrackTracingCondition extends AnyNestedCondition {

    public BugTrackTracingCondition() {
      super(ConfigurationPhase.REGISTER_BEAN);
    }

    @ConditionalOnProperty(name = "bugtracking.traces-sample-rate")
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
