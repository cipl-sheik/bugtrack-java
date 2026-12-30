package com.ciplnew.bugtracking.instrumentation.file;

import com.ciplnew.bugtracking.IScopes;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileNotFoundException;
import java.io.OutputStreamWriter;
import org.jetbrains.annotations.NotNull;

public final class BugTrackFileWriter extends OutputStreamWriter {
  public BugTrackFileWriter(final @NotNull String fileName) throws FileNotFoundException {
    super(new BugTrackFileOutputStream(fileName));
  }

  public BugTrackFileWriter(final @NotNull String fileName, final boolean append)
      throws FileNotFoundException {
    super(new BugTrackFileOutputStream(fileName, append));
  }

  public BugTrackFileWriter(final @NotNull File file) throws FileNotFoundException {
    super(new BugTrackFileOutputStream(file));
  }

  public BugTrackFileWriter(final @NotNull File file, final boolean append)
      throws FileNotFoundException {
    super(new BugTrackFileOutputStream(file, append));
  }

  public BugTrackFileWriter(final @NotNull FileDescriptor fd) {
    super(new BugTrackFileOutputStream(fd));
  }

  BugTrackFileWriter(final @NotNull File file, final boolean append, final @NotNull IScopes scopes)
      throws FileNotFoundException {
    super(new BugTrackFileOutputStream(file, append, scopes));
  }
}
