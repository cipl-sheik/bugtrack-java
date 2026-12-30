package com.ciplnew.bugtracking.spring.jakarta.cache;

import com.ciplnew.bugtracking.ScopesAdapter;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.cache.CacheManager;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;

/** Wraps {@link CacheManager} beans in {@link BugTrackCacheManagerWrapper} for instrumentation. */
@ApiStatus.Internal
public final class BugTrackCacheBeanPostProcessor implements BeanPostProcessor, PriorityOrdered {

  @Override
  public @NotNull Object postProcessAfterInitialization(
      final @NotNull Object bean, final @NotNull String beanName) throws BeansException {
    if (bean instanceof CacheManager cacheManager && !(bean instanceof BugTrackCacheManagerWrapper)) {
      return new BugTrackCacheManagerWrapper(cacheManager, ScopesAdapter.getInstance());
    }
    return bean;
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
