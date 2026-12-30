package com.ciplnew.bugtracking.samples.spring.jakarta;

import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackUserFilter;
import com.ciplnew.bugtracking.spring.jakarta.BugTrackUserProvider;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(BugTrackConfig.class)
public class AppConfig {

  @Bean
  BugTrackUserFilter bugtrackingUserFilter(
      final IScopes scopes, final List<BugTrackUserProvider> bugtrackingUserProviders) {
    return new BugTrackUserFilter(scopes, bugtrackingUserProviders);
  }
}
