package com.ciplnew.bugtracking.opentelemetry.agent;

import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.opentelemetry.agentless.BuildConfig;

public final class AgentlessMarker {
  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-opentelemetry-agentless", BuildConfig.VERSION_NAME);
  }
}
