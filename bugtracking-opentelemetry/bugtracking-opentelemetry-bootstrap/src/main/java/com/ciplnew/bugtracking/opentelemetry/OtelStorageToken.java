package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.context.Scope;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
final class OtelStorageToken implements IBugTrackLifecycleToken {

  private final @NotNull Scope otelScope;

  OtelStorageToken(final @NotNull Scope otelScope) {
    this.otelScope = otelScope;
  }

  @Override
  public void close() {
    otelScope.close();
  }
}
