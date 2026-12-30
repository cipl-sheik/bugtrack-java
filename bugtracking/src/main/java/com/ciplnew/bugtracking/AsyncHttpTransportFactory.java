package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.transport.AsyncHttpTransport;
import com.ciplnew.bugtracking.transport.ITransport;
import com.ciplnew.bugtracking.transport.RateLimiter;
import com.ciplnew.bugtracking.util.Objects;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/** Creates {@link AsyncHttpTransport}. */
@ApiStatus.Internal
public final class AsyncHttpTransportFactory implements ITransportFactory {

  @Override
  public @NotNull ITransport create(
      final @NotNull BugTrackOptions options, final @NotNull RequestDetails requestDetails) {
    Objects.requireNonNull(options, "options is required");
    Objects.requireNonNull(requestDetails, "requestDetails is required");

    return new AsyncHttpTransport(
        options,
        RateLimiter.create(options.getMonotonicTicker(), options),
        options.getTransportGate(),
        requestDetails);
  }
}
