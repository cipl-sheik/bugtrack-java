package com.ciplnew.bugtracking.samples.spring.jakarta;

import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.BugTrackOptions.TracesSamplerCallback;
import com.ciplnew.bugtracking.spring.jakarta.EnableBugTrack;
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTracingConfiguration;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

// NOTE: Replace the test DSN below with YOUR OWN DSN to see the events from this app in your BugTrack
// project/dashboard
@EnableBugTrack(
    dsn = "https://502f25099c204a2fbf4cb16edc5975d1@o447951.ingest.bugtracking.io/5428563",
    sendDefaultPii = true,
    maxRequestBodySize = BugTrackOptions.RequestSize.MEDIUM)
@Import(BugTrackTracingConfiguration.class)
public class BugTrackConfig {

  /**
   * Configures callback used to determine if transaction should be sampled.
   *
   * @return traces sampler callback
   */
  @Bean
  TracesSamplerCallback tracesSamplerCallback() {
    return samplingContext -> {
      HttpServletRequest request =
          (HttpServletRequest) samplingContext.getCustomSamplingContext().get("request");
      if ("/error".equals(request.getRequestURI())) {
        return 0.5d;
      } else {
        return 1.0d;
      }
    };
  }
}
