package com.ciplnew.bugtracking.spring7.opentelemetry;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.BugTrackOpenTelemetryMode;
import com.ciplnew.bugtracking.BugTrackOptions;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@Open
public class BugTrackOpenTelemetryAgentWithoutAutoInitConfiguration {

  @Bean
  @ConditionalOnMissingBean(name = "bugtrackingOpenTelemetryOptionsConfiguration")
  public @NotNull BugTrack.OptionsConfiguration<BugTrackOptions>
      bugtrackingOpenTelemetryOptionsConfiguration() {
    return options -> {
      BugTrackIntegrationPackageStorage.getInstance()
          .addIntegration("SpringBoot4OpenTelemetryAgentWithoutAutoInit");
      options.setOpenTelemetryMode(BugTrackOpenTelemetryMode.AGENT);
    };
  }
}
