package com.ciplnew.bugtracking.openfeign;

import feign.Capability;
import feign.Client;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ScopesAdapter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Adds BugTrack tracing capability to Feign clients. */
public final class BugTrackCapability implements Capability {

  private final @NotNull IScopes scopes;
  private final @Nullable BugTrackFeignClient.BeforeSpanCallback beforeSpan;

  public BugTrackCapability(
      final @NotNull IScopes scopes,
      final @Nullable BugTrackFeignClient.BeforeSpanCallback beforeSpan) {
    this.scopes = scopes;
    this.beforeSpan = beforeSpan;
  }

  public BugTrackCapability(final @Nullable BugTrackFeignClient.BeforeSpanCallback beforeSpan) {
    this(ScopesAdapter.getInstance(), beforeSpan);
  }

  public BugTrackCapability() {
    this(ScopesAdapter.getInstance(), null);
  }

  @Override
  public @NotNull Client enrich(final @NotNull Client client) {
    return new BugTrackFeignClient(client, scopes, beforeSpan);
  }
}
