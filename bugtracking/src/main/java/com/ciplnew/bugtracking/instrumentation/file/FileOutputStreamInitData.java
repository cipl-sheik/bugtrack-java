package com.ciplnew.bugtracking.instrumentation.file;

import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.BugTrackOptions;
import java.io.File;
import java.io.FileOutputStream;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class FileOutputStreamInitData {

  final @Nullable File file;
  final @Nullable ISpan span;
  final boolean append;
  final @NotNull FileOutputStream delegate;
  final @NotNull BugTrackOptions options;

  FileOutputStreamInitData(
      final @Nullable File file,
      final boolean append,
      final @Nullable ISpan span,
      final @NotNull FileOutputStream delegate,
      final @NotNull BugTrackOptions options) {
    this.file = file;
    this.append = append;
    this.span = span;
    this.delegate = delegate;
    this.options = options;
  }
}
