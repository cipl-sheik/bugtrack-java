package com.ciplnew.bugtracking.spring7;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.IScope;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IpAddressUtils;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.protocol.User;
import com.ciplnew.bugtracking.util.ExceptionUtils;
import com.ciplnew.bugtracking.util.Objects;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Sets the {@link User} on the {@link IScope} with information retrieved from {@link
 * BugTrackUserProvider}s.
 */
@Open
public class BugTrackUserFilter extends OncePerRequestFilter {
  private final @NotNull IScopes scopes;
  private final @NotNull List<BugTrackUserProvider> bugtrackingUserProviders;

  public BugTrackUserFilter(
      final @NotNull IScopes scopes, final @NotNull List<BugTrackUserProvider> bugtrackingUserProviders) {
    this.scopes = Objects.requireNonNull(scopes, "scopes are required");
    this.bugtrackingUserProviders =
        Objects.requireNonNull(bugtrackingUserProviders, "bugtrackingUserProviders list is required");
  }

  @Override
  protected void doFilterInternal(
      final @NotNull HttpServletRequest request,
      final @NotNull HttpServletResponse response,
      final @NotNull FilterChain chain)
      throws ServletException, IOException {
    final User user = new User();
    boolean providerFailed = false;
    for (final BugTrackUserProvider provider : bugtrackingUserProviders) {
      try {
        apply(user, provider.provideUser());
      } catch (Throwable e) {
        ExceptionUtils.rethrowIfFatal(e);
        providerFailed = true;
        scopes
            .getOptions()
            .getLogger()
            .log(
                BugTrackLevel.ERROR,
                e,
                "The BugTrackUserProvider callback %s threw an exception.",
                provider.getClass().getName());
      }
    }
    if (!providerFailed && scopes.getOptions().getDataCollectionResolver().isUserInfo()) {
      if (IpAddressUtils.isDefault(user.getIpAddress())) {
        // unset {{auto}} as it would set the server's ip address as a user ip address
        user.setIpAddress(null);
      }
    }
    scopes.setUser(providerFailed ? new User() : user);
    chain.doFilter(request, response);
  }

  private void apply(final @NotNull User existingUser, final @Nullable User userFromProvider) {
    if (userFromProvider != null) {
      Optional.ofNullable(userFromProvider.getEmail()).ifPresent(existingUser::setEmail);
      Optional.ofNullable(userFromProvider.getId()).ifPresent(existingUser::setId);
      Optional.ofNullable(userFromProvider.getIpAddress()).ifPresent(existingUser::setIpAddress);
      Optional.ofNullable(userFromProvider.getUsername()).ifPresent(existingUser::setUsername);
      if (userFromProvider.getData() != null && !userFromProvider.getData().isEmpty()) {
        Map<String, String> existingUserData = existingUser.getData();
        if (existingUserData == null) {
          existingUserData = new ConcurrentHashMap<>();
        }
        for (final Map.Entry<String, String> entry : userFromProvider.getData().entrySet()) {
          existingUserData.put(entry.getKey(), entry.getValue());
        }
        existingUser.setData(existingUserData);
      }
    }
  }

  @VisibleForTesting
  public @NotNull List<BugTrackUserProvider> getBugTrackUserProviders() {
    return bugtrackingUserProviders;
  }
}
