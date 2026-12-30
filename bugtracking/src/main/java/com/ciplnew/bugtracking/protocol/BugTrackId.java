package com.ciplnew.bugtracking.protocol;

import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.JsonDeserializer;
import com.ciplnew.bugtracking.JsonSerializable;
import com.ciplnew.bugtracking.ObjectReader;
import com.ciplnew.bugtracking.ObjectWriter;
import com.ciplnew.bugtracking.BugTrackUUID;
import com.ciplnew.bugtracking.util.StringUtils;
import com.ciplnew.bugtracking.util.UUIDStringUtils;
import java.io.IOException;
import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackId implements JsonSerializable {

  public static final BugTrackId EMPTY_ID =
      new BugTrackId(StringUtils.PROPER_NIL_UUID.replace("-", ""));

  private volatile @Nullable String value;
  private final @Nullable UUID uuid;

  public BugTrackId() {
    this((UUID) null);
  }

  public BugTrackId(@Nullable UUID uuid) {
    this.uuid = uuid;
  }

  public BugTrackId(final @NotNull String bugtrackIdString) {
    final @NotNull String normalized = StringUtils.normalizeUUID(bugtrackIdString);
    if (normalized.length() != 32 && normalized.length() != 36) {
      throw new IllegalArgumentException(
          "String representation of BugTrackId has either 32 (UUID no dashes) "
              + "or 36 characters long (completed UUID). Received: "
              + bugtrackIdString);
    }
    this.uuid = null;
    this.value = normalized.length() == 36 ? normalized.replace("-", "") : normalized;
  }

  private @NotNull String getValue() {
    String result = value;
    if (result == null) {
      synchronized (this) {
        result = value;
        if (result == null) {
          result =
              uuid != null
                  ? normalize(UUIDStringUtils.toBugTrackIdString(uuid))
                  : BugTrackUUID.generateBugTrackId();
          value = result;
        }
      }
    }
    return result;
  }

  @Override
  public String toString() {
    return getValue();
  }

  @Override
  public boolean equals(final @Nullable Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    BugTrackId bugtrackId = (BugTrackId) o;
    return getValue().equals(bugtrackId.getValue());
  }

  @Override
  public int hashCode() {
    return getValue().hashCode();
  }

  private @NotNull String normalize(@NotNull String uuidString) {
    return StringUtils.normalizeUUID(uuidString).replace("-", "");
  }

  // JsonSerializable

  @Override
  public void serialize(final @NotNull ObjectWriter writer, final @NotNull ILogger logger)
      throws IOException {
    writer.value(toString());
  }

  // JsonElementDeserializer

  public static final class Deserializer implements JsonDeserializer<BugTrackId> {
    @Override
    public @NotNull BugTrackId deserialize(@NotNull ObjectReader reader, @NotNull ILogger logger)
        throws Exception {
      return new BugTrackId(reader.nextString());
    }
  }
}
