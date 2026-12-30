package com.ciplnew.bugtracking;

import java.io.IOException;
import java.io.InputStream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@HybridSdkApi
public interface IEnvelopeReader {
  @Nullable
  BugTrackEnvelope read(@NotNull InputStream stream) throws IOException;
}
