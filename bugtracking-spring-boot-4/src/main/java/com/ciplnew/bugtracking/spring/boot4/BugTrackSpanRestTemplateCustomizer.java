package com.ciplnew.bugtracking.spring.boot4;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.spring7.tracing.BugTrackSpanClientHttpRequestInterceptor;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.springframework.boot.restclient.RestTemplateCustomizer;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.web.client.RestTemplate;

@Open
@SuppressWarnings("removal")
class BugTrackSpanRestTemplateCustomizer implements RestTemplateCustomizer {
  private final @NotNull BugTrackSpanClientHttpRequestInterceptor interceptor;

  public BugTrackSpanRestTemplateCustomizer(final @NotNull IScopes scopes) {
    this.interceptor = new BugTrackSpanClientHttpRequestInterceptor(scopes);
  }

  @Override
  public void customize(final @NotNull RestTemplate restTemplate) {
    final List<ClientHttpRequestInterceptor> existingInterceptors = restTemplate.getInterceptors();
    if (!existingInterceptors.contains(this.interceptor)) {
      final List<ClientHttpRequestInterceptor> interceptors = new ArrayList<>();
      interceptors.add(this.interceptor);
      interceptors.addAll(existingInterceptors);
      restTemplate.setInterceptors(interceptors);
    }
  }
}
