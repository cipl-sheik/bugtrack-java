package com.ciplnew.bugtracking.instrumentation.file;

import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.BugTrackOptions;
import java.io.File;
import java.io.FileInputStream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class FileInputStreamInitData {

  final @Nullable File file;
  final @Nullable ISpan span;
  final @NotNull FileInputStream delegate;
  final @NotNull BugTrackOptions options;

  FileInputStreamInitData(
      final @Nullable File file,
      final @Nullable ISpan span,
      final @NotNull FileInputStream delegate,
      final @NotNull BugTrackOptions options) {
    this.file = file;
    this.span = span;
    this.delegate = delegate;
    this.options = options;
  }
}
