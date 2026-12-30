package com.ciplnew.bugtracking.cache;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.HybridSdkApi;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import org.jetbrains.annotations.NotNull;

public interface IEnvelopeCache extends Iterable<BugTrackEnvelope> {

  @Deprecated
  void store(@NotNull BugTrackEnvelope envelope, @NotNull Hint hint);

  @HybridSdkApi
  default boolean storeEnvelope(@NotNull BugTrackEnvelope envelope, @NotNull Hint hint) {
    store(envelope, hint);
    return true;
  }

  @Deprecated
  default void store(@NotNull BugTrackEnvelope envelope) {
    storeEnvelope(envelope, new Hint());
  }

  void discard(@NotNull BugTrackEnvelope envelope);
}
