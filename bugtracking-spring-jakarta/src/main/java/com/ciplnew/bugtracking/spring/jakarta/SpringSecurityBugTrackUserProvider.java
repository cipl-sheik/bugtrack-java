package com.ciplnew.bugtracking.spring.jakarta;

import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.protocol.User;
import com.ciplnew.bugtracking.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Resolves user information from Spring Security {@link Authentication} obtained via {@link
 * SecurityContextHolder}.
 */
public final class SpringSecurityBugTrackUserProvider implements BugTrackUserProvider {
  private final @NotNull BugTrackOptions options;

  public SpringSecurityBugTrackUserProvider(final @NotNull BugTrackOptions options) {
    this.options = Objects.requireNonNull(options, "options is required");
  }

  @Override
  public @Nullable User provideUser() {
    if (options.getDataCollectionResolver().isUserInfo()) {
      final SecurityContext context = SecurityContextHolder.getContext();
      if (context != null && context.getAuthentication() != null) {
        final User user = new User();
        user.setUsername(context.getAuthentication().getName());
        return user;
      }
    }
    return null;
  }
}
