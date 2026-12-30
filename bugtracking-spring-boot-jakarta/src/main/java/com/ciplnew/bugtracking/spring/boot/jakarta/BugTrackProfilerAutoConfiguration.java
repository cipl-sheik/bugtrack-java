package com.ciplnew.bugtracking.spring.boot.jakarta;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackProfilerConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(
    name = {
      "com.ciplnew.bugtracking.opentelemetry.agent.AgentMarker",
      "com.ciplnew.bugtracking.asyncprofiler.profiling.JavaContinuousProfiler"
    })
@Open
@Import(BugTrackProfilerConfiguration.class)
public class BugTrackProfilerAutoConfiguration {}
