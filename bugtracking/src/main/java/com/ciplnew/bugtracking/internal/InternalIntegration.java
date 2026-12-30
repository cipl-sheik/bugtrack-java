package com.ciplnew.bugtracking.internal;

import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.BugTrackOptions;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * An SDK integration that needs the SDK's internal services. Customers create integrations before
 * {@code BugTrack.init}, so they can't be constructor-injected; {@code BugTrack.init} hands them over
 * here instead.
 */
@ApiStatus.Internal
public interface InternalIntegration extends Integration {

  void register(
      @NotNull IScopes scopes, @NotNull BugTrackOptions options, @NotNull InternalServices services);
}
