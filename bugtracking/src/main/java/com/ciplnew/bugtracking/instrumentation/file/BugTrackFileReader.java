package com.ciplnew.bugtracking.instrumentation.file;

import com.ciplnew.bugtracking.IScopes;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileNotFoundException;
import java.io.InputStreamReader;
import org.jetbrains.annotations.NotNull;

public final class BugTrackFileReader extends InputStreamReader {
  public BugTrackFileReader(final @NotNull String fileName) throws FileNotFoundException {
    super(new BugTrackFileInputStream(fileName));
  }

  public BugTrackFileReader(final @NotNull File file) throws FileNotFoundException {
    super(new BugTrackFileInputStream(file));
  }

  public BugTrackFileReader(final @NotNull FileDescriptor fd) {
    super(new BugTrackFileInputStream(fd));
  }

  BugTrackFileReader(final @NotNull File file, final @NotNull IScopes scopes)
      throws FileNotFoundException {
    super(new BugTrackFileInputStream(file, scopes));
  }
}
