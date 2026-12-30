package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.protocol.profiling.BugTrackProfile;
import java.io.IOException;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * Interface for converting JFR (Java Flight Recorder) files to BugTrack profiles. This abstraction
 * allows different profiling implementations to be used without direct dependencies between
 * modules.
 */
@ApiStatus.Internal
public interface IProfileConverter {

  /**
   * Converts a JFR file to a BugTrackProfile.
   *
   * @param jfrFilePath The path to the JFR file to convert
   * @return The converted BugTrackProfile
   * @throws IOException If an error occurs while reading or converting the file
   */
  @NotNull
  BugTrackProfile convertFromFile(@NotNull String jfrFilePath) throws IOException;
}
