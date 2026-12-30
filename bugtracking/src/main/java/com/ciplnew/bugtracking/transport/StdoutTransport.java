package com.ciplnew.bugtracking.transport;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.ISerializer;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import com.ciplnew.bugtracking.util.Objects;
import java.io.IOException;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class StdoutTransport implements ITransport {

  private final @NotNull ISerializer serializer;

  public StdoutTransport(final @NotNull ISerializer serializer) {
    this.serializer = Objects.requireNonNull(serializer, "Serializer is required");
  }

  @Override
  public void send(final @NotNull BugTrackEnvelope envelope, final @NotNull Hint hint)
      throws IOException {
    Objects.requireNonNull(envelope, "BugTrackEnvelope is required");

    try {
      serializer.serialize(envelope, System.out);
    } catch (Throwable e) {
      // TODO: debug log so we be aware serialization failed here
      // do nothing
    }
  }

  @Override
  public void flush(long timeoutMillis) {
    System.out.println("Flushing");
  }

  @Override
  public @Nullable RateLimiter getRateLimiter() {
    return null;
  }

  @Override
  public void close() {}

  @Override
  public void close(final boolean isRestarting) {}
}
