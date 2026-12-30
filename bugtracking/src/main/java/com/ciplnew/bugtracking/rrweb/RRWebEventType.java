package com.ciplnew.bugtracking.rrweb;

import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.JsonDeserializer;
import com.ciplnew.bugtracking.JsonSerializable;
import com.ciplnew.bugtracking.ObjectReader;
import com.ciplnew.bugtracking.ObjectWriter;
import java.io.IOException;
import org.jetbrains.annotations.NotNull;

public enum RRWebEventType implements JsonSerializable {
  DomContentLoaded,
  Load,
  FullSnapshot,
  IncrementalSnapshot,
  Meta,
  Custom,
  Plugin;

  // temp fix for JDK 21: The rrweb protocol encodes these enums by ordinal.
  @SuppressWarnings("EnumOrdinal")
  @Override
  public void serialize(final @NotNull ObjectWriter writer, final @NotNull ILogger logger)
      throws IOException {
    writer.value(ordinal());
  }

  public static final class Deserializer implements JsonDeserializer<RRWebEventType> {
    // temp fix for JDK 21: The rrweb protocol encodes these enums by ordinal.
    @SuppressWarnings("EnumOrdinal")
    @Override
    public @NotNull RRWebEventType deserialize(
        final @NotNull ObjectReader reader, final @NotNull ILogger logger) throws Exception {
      return RRWebEventType.values()[reader.nextInt()];
    }
  }
}
