package com.ciplnew.bugtracking.opentelemetry.agent;

import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.opentelemetry.agentless.spring.BuildConfig;

public final class AgentlessSpringMarker {
  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage(
            "maven:io.github.cipl-sheik:bugtracking-opentelemetry-agentless-spring", BuildConfig.VERSION_NAME);
  }
}
