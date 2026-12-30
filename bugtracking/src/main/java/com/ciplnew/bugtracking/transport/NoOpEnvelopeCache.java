package com.ciplnew.bugtracking.transport;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.HybridSdkApi;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import com.ciplnew.bugtracking.cache.IEnvelopeCache;
import java.util.Collections;
import java.util.Iterator;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@HybridSdkApi
@ApiStatus.Internal
public final class NoOpEnvelopeCache implements IEnvelopeCache {
  private static final NoOpEnvelopeCache instance = new NoOpEnvelopeCache();

  public static NoOpEnvelopeCache getInstance() {
    return instance;
  }

  @SuppressWarnings("deprecation")
  @Override
  public void store(@NotNull BugTrackEnvelope envelope, @NotNull Hint hint) {}

  @Override
  public boolean storeEnvelope(@NotNull BugTrackEnvelope envelope, @NotNull Hint hint) {
    return false;
  }

  @Override
  public void discard(@NotNull BugTrackEnvelope envelope) {}

  @NotNull
  @Override
  public Iterator<BugTrackEnvelope> iterator() {
    return Collections.emptyIterator();
  }
}
