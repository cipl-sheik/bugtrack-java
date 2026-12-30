package com.ciplnew.bugtracking.spring.boot.jakarta;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackSpanClientHttpRequestInterceptor;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.web.client.RestClient;

@Open
class BugTrackSpanRestClientCustomizer implements RestClientCustomizer {
  private final @NotNull BugTrackSpanClientHttpRequestInterceptor interceptor;

  public BugTrackSpanRestClientCustomizer(final @NotNull IScopes scopes) {
    this.interceptor = new BugTrackSpanClientHttpRequestInterceptor(scopes, false);
  }

  @Override
  public void customize(final @NotNull RestClient.Builder restClientBuilder) {
    restClientBuilder.requestInterceptors(clientHttpRequestInterceptors -> {
      // As the BugTrackSpanClientHttpRequestInterceptor is being created in this class, this
      // might not work
      // if somebody registers it from an outside.
      if (!clientHttpRequestInterceptors.contains(interceptor)) {
        clientHttpRequestInterceptors.add(interceptor);
      }
    });
  }
}
