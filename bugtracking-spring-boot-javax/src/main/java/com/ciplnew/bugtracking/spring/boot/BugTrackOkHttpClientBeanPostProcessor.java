package com.ciplnew.bugtracking.spring.boot;

import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.okhttp.BugTrackOkHttpEventListener;
import com.ciplnew.bugtracking.okhttp.BugTrackOkHttpInterceptor;
import okhttp3.Call;
import okhttp3.EventListener;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;

final class BugTrackOkHttpClientBeanPostProcessor implements BeanPostProcessor, PriorityOrdered {

  @Override
  public @NotNull Object postProcessAfterInitialization(
      final @NotNull Object bean, final @NotNull String beanName) throws BeansException {
    if (!(bean instanceof OkHttpClient)) {
      return bean;
    }

    final @NotNull OkHttpClient client = (OkHttpClient) bean;
    if (client.getClass() != OkHttpClient.class) {
      ScopesAdapter.getInstance()
          .getOptions()
          .getLogger()
          .log(
              BugTrackLevel.WARNING,
              "BugTrack OkHttp auto-instrumentation skipped for bean '%s' (%s) because replacing "
                  + "an OkHttpClient subclass would not preserve its type. Configure BugTrack "
                  + "instrumentation manually for this client.",
              beanName,
              client.getClass().getName());
      return client;
    }

    final boolean addInterceptor = !hasBugTrackInterceptor(client);
    final boolean wrapEventListener =
        !(client.eventListenerFactory() instanceof BugTrackEventListenerFactory);
    if (!addInterceptor && !wrapEventListener) {
      return client;
    }

    final @NotNull OkHttpClient.Builder builder = client.newBuilder();
    if (addInterceptor) {
      builder.addInterceptor(new BugTrackOkHttpInterceptor());
    }
    if (wrapEventListener) {
      builder.eventListenerFactory(new BugTrackEventListenerFactory(client.eventListenerFactory()));
    }
    return builder.build();
  }

  private static boolean hasBugTrackInterceptor(final @NotNull OkHttpClient client) {
    for (final @NotNull Interceptor interceptor : client.interceptors()) {
      if (interceptor instanceof BugTrackOkHttpInterceptor) {
        return true;
      }
    }
    return false;
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }

  private static final class BugTrackEventListenerFactory implements EventListener.Factory {
    private final @NotNull EventListener.Factory delegate;

    private BugTrackEventListenerFactory(final @NotNull EventListener.Factory delegate) {
      this.delegate = delegate;
    }

    @Override
    public @NotNull EventListener create(final @NotNull Call call) {
      final @NotNull EventListener original = delegate.create(call);
      if (original instanceof BugTrackOkHttpEventListener) {
        return original;
      }
      return new BugTrackOkHttpEventListener(ScopesAdapter.getInstance(), original);
    }
  }
}
