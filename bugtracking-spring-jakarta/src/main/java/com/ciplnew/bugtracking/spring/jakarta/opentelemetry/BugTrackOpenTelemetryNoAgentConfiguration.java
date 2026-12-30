package com.ciplnew.bugtracking.spring.jakarta.opentelemetry;

import com.jakewharton.nopen.annotation.Open;
import io.opentelemetry.api.OpenTelemetry;
import com.ciplnew.bugtracking.ISpanFactory;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.BugTrackOpenTelemetryMode;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.opentelemetry.OtelSpanFactory;
import com.ciplnew.bugtracking.opentelemetry.BugTrackAutoConfigurationCustomizerProvider;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@Open
public class BugTrackOpenTelemetryNoAgentConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public static ISpanFactory openTelemetrySpanFactory(OpenTelemetry openTelemetry) {
    return new OtelSpanFactory(openTelemetry);
  }

  @Bean
  @ConditionalOnMissingBean(name = "bugtrackOpenTelemetryOptionsConfiguration")
  public @NotNull BugTrack.OptionsConfiguration<BugTrackOptions>
      bugtrackOpenTelemetryOptionsConfiguration() {
    return options -> {
      BugTrackIntegrationPackageStorage.getInstance()
          .addIntegration("SpringBoot3OpenTelemetryNoAgent");
      BugTrackAutoConfigurationCustomizerProvider.skipInit = true;
      options.setOpenTelemetryMode(BugTrackOpenTelemetryMode.AGENTLESS_SPRING);
    };
  }
}
