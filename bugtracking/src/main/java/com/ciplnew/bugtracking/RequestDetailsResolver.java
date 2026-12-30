package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.appradar.AppRadarConfig;
import com.ciplnew.bugtracking.util.Objects;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Resolves {@link RequestDetails} for AppRadar ingest. */
@ApiStatus.Experimental
public final class RequestDetailsResolver {
  private static final String USER_AGENT = "User-Agent";
  private static final String BUGTRACK_KEY = "X-BugTrack-Key";

  private final @Nullable String bugtrackClientName;

  public RequestDetailsResolver(
      final @NotNull String dsn, final @Nullable String bugtrackClientName) {
    Objects.requireNonNull(dsn, "dsn is required");
    this.bugtrackClientName = bugtrackClientName;
  }

  @ApiStatus.Internal
  public RequestDetailsResolver(final @NotNull BugTrackOptions options) {
    Objects.requireNonNull(options, "options is required");
    this.bugtrackClientName = options.getBugTrackClientName();
  }

  @NotNull
  public RequestDetails resolve() {
    final String ingestUrl = AppRadarConfig.getIngestUrl();
    final String apiKey = AppRadarConfig.getApiKey();
    if (ingestUrl == null || apiKey == null) {
      throw new IllegalArgumentException("AppRadar ingest URL and API key are required.");
    }

    final Map<String, String> headers = new HashMap<>();
    headers.put(USER_AGENT, bugtrackClientName != null ? bugtrackClientName : "bugtrack-java");
    headers.put(BUGTRACK_KEY, apiKey);
    headers.put("Content-Type", "application/json");
    headers.put("Accept", "application/json");

    return new RequestDetails(ingestUrl, headers);
  }
}
