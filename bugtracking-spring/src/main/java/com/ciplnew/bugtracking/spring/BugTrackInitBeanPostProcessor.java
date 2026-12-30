package com.ciplnew.bugtracking.spring;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.EventProcessor;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ITransportFactory;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.BugTrackOptions.TracesSamplerCallback;
import com.ciplnew.bugtracking.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

/**
 * Initializes BugTrack after all beans are registered. Closes BugTrack on Spring application context
 * destroy.
 */
@Open
public class BugTrackInitBeanPostProcessor
    implements BeanPostProcessor, ApplicationContextAware, DisposableBean {
  private @Nullable ApplicationContext applicationContext;

  private final @NotNull IScopes scopes;

  public BugTrackInitBeanPostProcessor() {
    this(ScopesAdapter.getInstance());
  }

  BugTrackInitBeanPostProcessor(final @NotNull IScopes scopes) {
    Objects.requireNonNull(scopes, "scopes are required");
    this.scopes = scopes;
  }

  @Override
  @SuppressWarnings({"unchecked", "deprecation"})
  public @NotNull Object postProcessAfterInitialization(
      final @NotNull Object bean, @NotNull final String beanName) throws BeansException {
    if (bean instanceof BugTrackOptions) {
      final BugTrackOptions options = (BugTrackOptions) bean;

      if (applicationContext != null) {
        applicationContext
            .getBeanProvider(TracesSamplerCallback.class)
            .ifAvailable(options::setTracesSampler);
        applicationContext
            .getBeanProvider(ITransportFactory.class)
            .ifAvailable(options::setTransportFactory);
        applicationContext
            .getBeanProvider(BugTrackOptions.BeforeSendCallback.class)
            .ifAvailable(options::setBeforeSend);
        applicationContext
            .getBeanProvider(BugTrackOptions.BeforeSendTransactionCallback.class)
            .ifAvailable(options::setBeforeSendTransaction);
        applicationContext
            .getBeanProvider(BugTrackOptions.BeforeBreadcrumbCallback.class)
            .ifAvailable(options::setBeforeBreadcrumb);
        applicationContext
            .getBeanProvider(BugTrackOptions.OnDiscardCallback.class)
            .ifAvailable(options::setOnDiscard);
        applicationContext
            .getBeansOfType(EventProcessor.class)
            .values()
            .forEach(options::addEventProcessor);
        applicationContext
            .getBeansOfType(Integration.class)
            .values()
            .forEach(options::addIntegration);
        applicationContext
            .getBeanProvider(BugTrack.OptionsConfiguration.class)
            .ifAvailable(optionsConfiguration -> optionsConfiguration.configure(options));
      }
      BugTrack.init(options);
    }
    return bean;
  }

  @Override
  public void setApplicationContext(final @NotNull ApplicationContext applicationContext)
      throws BeansException {
    this.applicationContext = applicationContext;
  }

  @Override
  public void destroy() {
    scopes.close();
  }
}
