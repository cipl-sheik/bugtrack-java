package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.vendor.gson.stream.JsonToken;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackLogEvents implements JsonUnknown, JsonSerializable {

  private @NotNull List<BugTrackLogEvent> items;
  private @Nullable Map<String, Object> unknown;

  public BugTrackLogEvents(final @NotNull List<BugTrackLogEvent> items) {
    this.items = items;
  }

  public @NotNull List<BugTrackLogEvent> getItems() {
    return items;
  }

  // region json
  public static final class JsonKeys {
    public static final String ITEMS = "items";
  }

  @Override
  @SuppressWarnings("JdkObsolete")
  public void serialize(final @NotNull ObjectWriter writer, final @NotNull ILogger logger)
      throws IOException {
    writer.beginObject();

    writer.name(JsonKeys.ITEMS).value(logger, items);

    if (unknown != null) {
      for (String key : unknown.keySet()) {
        Object value = unknown.get(key);
        writer.name(key).value(logger, value);
      }
    }

    writer.endObject();
  }

  @Override
  public @Nullable Map<String, Object> getUnknown() {
    return unknown;
  }

  @Override
  public void setUnknown(final @Nullable Map<String, Object> unknown) {
    this.unknown = unknown;
  }

  public static final class Deserializer implements JsonDeserializer<BugTrackLogEvents> {

    @SuppressWarnings("unchecked")
    @Override
    public @NotNull BugTrackLogEvents deserialize(
        final @NotNull ObjectReader reader, final @NotNull ILogger logger) throws Exception {
      @Nullable Map<String, Object> unknown = null;
      @Nullable List<BugTrackLogEvent> items = null;

      reader.beginObject();
      while (reader.peek() == JsonToken.NAME) {
        final String nextName = reader.nextName();
        switch (nextName) {
          case JsonKeys.ITEMS:
            items = reader.nextListOrNull(logger, new BugTrackLogEvent.Deserializer());
            break;
          default:
            if (unknown == null) {
              unknown = new HashMap<>();
            }
            reader.nextUnknown(logger, unknown, nextName);
            break;
        }
      }
      reader.endObject();

      if (items == null) {
        final String message = "Missing required field \"" + JsonKeys.ITEMS + "\"";
        final Exception exception = new IllegalStateException(message);
        logger.log(BugTrackLevel.ERROR, message, exception);
        throw exception;
      }

      final BugTrackLogEvents logEvent = new BugTrackLogEvents(items);

      logEvent.setUnknown(unknown);

      return logEvent;
    }
  }
  // endregion json
}
