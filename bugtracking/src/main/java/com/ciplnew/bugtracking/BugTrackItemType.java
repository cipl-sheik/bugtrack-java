package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.clientreport.ClientReport;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import java.io.IOException;
import java.util.Locale;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public enum BugTrackItemType implements JsonSerializable {
  Session("session"),
  Event("event"), // DataCategory.Error
  UserFeedback("user_report"), // BugTrack backend still uses user_report
  Attachment("attachment"),
  Transaction("transaction"),
  Profile("profile"),
  ProfileChunk("profile_chunk"),
  ClientReport("client_report"),
  ReplayEvent("replay_event"),
  ReplayRecording("replay_recording"),
  ReplayVideo("replay_video"),
  CheckIn("check_in"),
  Feedback("feedback"),
  Log("log"),
  TraceMetric("trace_metric"),
  Span("span"),
  Unknown("__unknown__"); // DataCategory.Unknown

  private final String itemType;

  public static BugTrackItemType resolve(Object item) {
    if (item instanceof BugTrackEvent) {
      return ((BugTrackEvent) item).getContexts().getFeedback() == null ? Event : Feedback;
    } else if (item instanceof BugTrackTransaction) {
      return Transaction;
    } else if (item instanceof Session) {
      return Session;
    } else if (item instanceof ClientReport) {
      return ClientReport;
    } else {
      return Attachment;
    }
  }

  BugTrackItemType(final String itemType) {
    this.itemType = itemType;
  }

  public String getItemType() {
    return itemType;
  }

  public static @NotNull BugTrackItemType valueOfLabel(String itemType) {
    for (BugTrackItemType bugtrackItemType : values()) {
      if (bugtrackItemType.itemType.equals(itemType)) {
        return bugtrackItemType;
      }
    }
    return Unknown;
  }

  @Override
  public void serialize(final @NotNull ObjectWriter writer, final @NotNull ILogger logger)
      throws IOException {
    writer.value(itemType);
  }

  public static final class Deserializer implements JsonDeserializer<BugTrackItemType> {

    @Override
    public @NotNull BugTrackItemType deserialize(
        @NotNull ObjectReader reader, @NotNull ILogger logger) throws Exception {
      return BugTrackItemType.valueOfLabel(reader.nextString().toLowerCase(Locale.ROOT));
    }
  }
}
