package com.ciplnew.bugtracking;

import java.io.IOException;
import java.util.Locale;
import org.jetbrains.annotations.NotNull;

/** the BugTrackLevel for Logs */
@HybridSdkApi
public enum BugTrackLogLevel implements JsonSerializable {
  // Unreal maps the constants by ordinal, so keep their order.
  TRACE(1),
  DEBUG(5),
  INFO(9),
  WARN(13),
  ERROR(17),
  FATAL(21);

  private final int severityNumber;

  private BugTrackLogLevel(int severityNumber) {
    this.severityNumber = severityNumber;
  }

  public int getSeverityNumber() {
    return severityNumber;
  }

  @Override
  public void serialize(final @NotNull ObjectWriter writer, final @NotNull ILogger logger)
      throws IOException {
    writer.value(name().toLowerCase(Locale.ROOT));
  }

  public static final class Deserializer implements JsonDeserializer<BugTrackLogLevel> {

    @Override
    public @NotNull BugTrackLogLevel deserialize(
        @NotNull ObjectReader reader, @NotNull ILogger logger) throws Exception {
      return BugTrackLogLevel.valueOf(reader.nextString().toUpperCase(Locale.ROOT));
    }
  }
}
