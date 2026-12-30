package com.ciplnew.bugtracking.samples.spring7;

import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.spring7.tracing.BugTrackSpanClientHttpRequestInterceptor;
import java.util.Collections;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@Configuration
@EnableAspectJAutoProxy(proxyTargetClass = true)
@ComponentScan("com.ciplnew.bugtracking.samples.spring7")
@EnableWebMvc
public class WebConfig {

  /**
   * Creates a {@link RestTemplate} which calls are intercepted with {@link
   * BugTrackSpanClientHttpRequestInterceptor} to create spans around HTTP calls.
   *
   * @param scopes - bugtracking scopes
   * @return RestTemplate
   */
  @Bean
  @SuppressWarnings("removal")
  RestTemplate restTemplate(IScopes scopes) {
    RestTemplate restTemplate = new RestTemplate();
    BugTrackSpanClientHttpRequestInterceptor bugtrackingRestTemplateInterceptor =
        new BugTrackSpanClientHttpRequestInterceptor(scopes);
    restTemplate.setInterceptors(Collections.singletonList(bugtrackingRestTemplateInterceptor));
    return restTemplate;
  }
}
