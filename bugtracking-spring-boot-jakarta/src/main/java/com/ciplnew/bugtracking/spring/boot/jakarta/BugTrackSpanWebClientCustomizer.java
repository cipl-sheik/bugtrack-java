package com.ciplnew.bugtracking.spring.boot.jakarta;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackSpanClientWebRequestFilter;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.web.reactive.function.client.WebClientCustomizer;
import org.springframework.web.reactive.function.client.WebClient;

@Open
class BugTrackSpanWebClientCustomizer implements WebClientCustomizer {
  private final @NotNull BugTrackSpanClientWebRequestFilter filter;

  public BugTrackSpanWebClientCustomizer(final @NotNull IScopes scopes) {
    this.filter = new BugTrackSpanClientWebRequestFilter(scopes);
  }

  @Override
  public void customize(WebClient.Builder webClientBuilder) {
    webClientBuilder.filter(this.filter);
  }
}
