package com.ciplnew.bugtracking.spring;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IContinuousProfiler;
import com.ciplnew.bugtracking.IProfileConverter;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.util.InitUtil;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Handles late initialization of the profiler if the application is run with the OTEL Agent in
 * auto-init mode. In that case the agent cannot initialize the profiler yet and falls back to No-Op
 * implementations. This Configuration sets the profiler and converter on the options if that was
 * the case.
 */
@Configuration(proxyBeanMethods = false)
@Open
public class BugTrackProfilerConfiguration {

  @Bean
  @ConditionalOnMissingBean(name = "bugtrackingOpenTelemetryProfilerConfiguration")
  // Spring creates this bean before BugTrack.init, so there are no internal services to take the
  // executor from yet.
  @SuppressWarnings("deprecation")
  public IContinuousProfiler bugtrackingOpenTelemetryProfilerConfiguration() {
    BugTrackOptions options = BugTrack.getGlobalScope().getOptions();

    if (BugTrack.isEnabled()) {
      return InitUtil.initializeProfiler(options);
    } else {
      return options.getContinuousProfiler();
    }
  }

  @Bean
  @ConditionalOnMissingBean(name = "bugtrackingOpenTelemetryProfilerConverterConfiguration")
  public IProfileConverter bugtrackingOpenTelemetryProfilerConverterConfiguration() {
    BugTrackOptions options = BugTrack.getGlobalScope().getOptions();

    if (BugTrack.isEnabled()) {
      return InitUtil.initializeProfileConverter(options);
    } else {
      return options.getProfilerConverter();
    }
  }
}
