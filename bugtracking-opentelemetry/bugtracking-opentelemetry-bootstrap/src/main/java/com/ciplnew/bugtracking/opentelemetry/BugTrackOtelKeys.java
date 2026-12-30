package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.context.ContextKey;
import com.ciplnew.bugtracking.Baggage;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.BugTrackTraceHeader;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class BugTrackOtelKeys {

  public static final @NotNull ContextKey<BugTrackTraceHeader> BUGTRACK_TRACE_KEY =
      ContextKey.named("bugtracking.trace");
  public static final @NotNull ContextKey<Baggage> BUGTRACK_BAGGAGE_KEY =
      ContextKey.named("bugtracking.baggage");
  public static final @NotNull ContextKey<IScopes> BUGTRACK_SCOPES_KEY =
      ContextKey.named("bugtracking.scopes");
}
