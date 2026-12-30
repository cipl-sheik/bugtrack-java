package com.ciplnew.bugtracking.cache;

import static com.ciplnew.bugtracking.BugTrackLevel.ERROR;

import com.ciplnew.bugtracking.ISerializer;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import com.ciplnew.bugtracking.BugTrackEnvelopeItem;
import com.ciplnew.bugtracking.BugTrackItemType;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.Session;
import com.ciplnew.bugtracking.clientreport.DiscardReason;
import com.ciplnew.bugtracking.util.LazyDirectory;
import com.ciplnew.bugtracking.util.LazyEvaluator;
import com.ciplnew.bugtracking.util.Objects;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

abstract class CacheStrategy {

  @SuppressWarnings("CharsetObjectCanBeUsed")
  protected static final Charset UTF_8 = Charset.forName("UTF-8");

  protected @NotNull BugTrackOptions options;
  protected final @NotNull LazyEvaluator<ISerializer> serializer =
      new LazyEvaluator<>(() -> options.getSerializer());
  protected final @NotNull LazyDirectory directory;
  private final int maxSize;

  CacheStrategy(
      final @NotNull BugTrackOptions options,
      final @NotNull String directoryPath,
      final int maxSize) {
    Objects.requireNonNull(directoryPath, "Directory is required.");
    this.options = Objects.requireNonNull(options, "BugTrackOptions is required.");
    this.directory = new LazyDirectory(directoryPath);
    this.maxSize = maxSize;
  }

  /**
   * Check if a dir. is valid and have write and read permission
   *
   * @return true if valid and has permissions or false otherwise
   */
  protected boolean isDirectoryValid() {
    final File dir = directory.getFile();
    if (!dir.isDirectory() || !dir.canWrite() || !dir.canRead()) {
      options
          .getLogger()
          .log(
              ERROR, "The directory for caching files is inaccessible.: %s", dir.getAbsolutePath());
      return false;
    }
    return true;
  }

  /**
   * Sort files from oldest to the newest using the lastModified method
   *
   * @param files the Files
   */
  private void sortFilesOldestToNewest(@NotNull File[] files) {
    // just sort it if more than 1 file
    if (files.length > 1) {
      Arrays.sort(files, (f1, f2) -> Long.compare(f1.lastModified(), f2.lastModified()));
    }
  }

  /**
   * Rotates the caching folder if full, deleting the oldest files first
   *
   * @param files the Files
   */
  protected void rotateCacheIfNeeded(final @NotNull File[] files) {
    final int length = files.length;
    if (length >= maxSize) {
      options
          .getLogger()
          .log(BugTrackLevel.WARNING, "Cache folder if full (respecting maxSize). Rotating files");
      final int totalToBeDeleted = (length - maxSize) + 1;

      sortFilesOldestToNewest(files);

      final File[] notDeletedFiles = Arrays.copyOfRange(files, totalToBeDeleted, length);

      // delete files from the top of the Array as its sorted by the oldest to the newest
      for (int i = 0; i < totalToBeDeleted; i++) {
        final File file = files[i];

        // move init flag if necessary
        moveInitFlagIfNecessary(file, notDeletedFiles);

        if (!file.delete()) {
          options
              .getLogger()
              .log(BugTrackLevel.WARNING, "File can't be deleted: %s", file.getAbsolutePath());
        }
      }
    }
  }

  private void moveInitFlagIfNecessary(
      final @NotNull File currentFile, final @NotNull File[] notDeletedFiles) {
    final BugTrackEnvelope currentEnvelope = readEnvelope(currentFile);

    if (currentEnvelope == null || !isValidEnvelope(currentEnvelope)) {
      return;
    }

    options
        .getClientReportRecorder()
        .recordLostEnvelope(DiscardReason.CACHE_OVERFLOW, currentEnvelope);

    final Session currentSession = getFirstSession(currentEnvelope);

    if (currentSession == null || !isValidSession(currentSession)) {
      return;
    }

    // nothing to do if its not true
    final Boolean currentSessionInit = currentSession.getInit();
    if (currentSessionInit == null || !currentSessionInit) {
      return;
    }

    // we need to move the init flag
    for (final File notDeletedFile : notDeletedFiles) {
      final BugTrackEnvelope envelope = readEnvelope(notDeletedFile);

      if (envelope == null || !isValidEnvelope(envelope)) {
        continue;
      }

      BugTrackEnvelopeItem newSessionItem = null;
      final Iterator<BugTrackEnvelopeItem> itemsIterator = envelope.getItems().iterator();

      while (itemsIterator.hasNext()) {
        final BugTrackEnvelopeItem envelopeItem = itemsIterator.next();

        if (!isSessionType(envelopeItem)) {
          continue;
        }

        final Session session = readSession(envelopeItem);

        if (session == null || !isValidSession(session)) {
          continue;
        }

        final Boolean init = session.getInit();
        if (init != null && init) {
          options
              .getLogger()
              .log(ERROR, "Session %s has 2 times the init flag.", currentSession.getSessionId());
          return;
        }

        if (currentSession.getSessionId() != null
            && currentSession.getSessionId().equals(session.getSessionId())) {
          session.setInitAsTrue();
          try {
            newSessionItem = BugTrackEnvelopeItem.fromSession(serializer.getValue(), session);
            // remove item from envelope items so we can replace with the new one that has the
            // init flag true
            itemsIterator.remove();
          } catch (IOException e) {
            options
                .getLogger()
                .log(
                    ERROR,
                    e,
                    "Failed to create new envelope item for the session %s",
                    currentSession.getSessionId());
          }

          break;
        }
      }

      if (newSessionItem != null) {
        final BugTrackEnvelope newEnvelope = buildNewEnvelope(envelope, newSessionItem);

        long notDeletedFileTimestamp = notDeletedFile.lastModified();
        if (!notDeletedFile.delete()) {
          options
              .getLogger()
              .log(
                  BugTrackLevel.WARNING,
                  "File can't be deleted: %s",
                  notDeletedFile.getAbsolutePath());
        }

        saveNewEnvelope(newEnvelope, notDeletedFile, notDeletedFileTimestamp);
        break;
      }
    }
  }

  private @Nullable BugTrackEnvelope readEnvelope(final @NotNull File file) {
    try (final InputStream inputStream = new BufferedInputStream(new FileInputStream(file))) {
      return serializer.getValue().deserializeEnvelope(inputStream);
    } catch (IOException e) {
      options.getLogger().log(ERROR, "Failed to deserialize the envelope.", e);
    }

    return null;
  }

  private @Nullable Session getFirstSession(final @NotNull BugTrackEnvelope envelope) {
    for (final BugTrackEnvelopeItem item : envelope.getItems()) {
      if (!isSessionType(item)) {
        continue;
      }

      // we are assuming that there's only 1 session per envelope for now
      return readSession(item);
    }
    return null;
  }

  private boolean isValidSession(final @NotNull Session session) {
    if (!session.getStatus().equals(Session.State.Ok)) {
      return false;
    }

    final String sessionId = session.getSessionId();

    return sessionId != null;
  }

  private boolean isSessionType(final @Nullable BugTrackEnvelopeItem item) {
    if (item == null) {
      return false;
    }

    return item.getHeader().getType().equals(BugTrackItemType.Session);
  }

  private @Nullable Session readSession(final @NotNull BugTrackEnvelopeItem item) {
    try (final Reader reader =
        new BufferedReader(
            new InputStreamReader(new ByteArrayInputStream(item.getData()), UTF_8))) {
      return serializer.getValue().deserialize(reader, Session.class);
    } catch (Throwable e) {
      options.getLogger().log(ERROR, "Failed to deserialize the session.", e);
    }
    return null;
  }

  private void saveNewEnvelope(
      final @NotNull BugTrackEnvelope envelope, final @NotNull File file, final long timestamp) {
    try (final OutputStream outputStream = new FileOutputStream(file)) {
      serializer.getValue().serialize(envelope, outputStream);
      // we need to set the same timestamp so the sorting from oldest to newest wont break.
      file.setLastModified(timestamp);
    } catch (Throwable e) {
      options.getLogger().log(ERROR, "Failed to serialize the new envelope to the disk.", e);
    }
  }

  private @NotNull BugTrackEnvelope buildNewEnvelope(
      final @NotNull BugTrackEnvelope envelope, final @NotNull BugTrackEnvelopeItem sessionItem) {
    final List<BugTrackEnvelopeItem> newEnvelopeItems = new ArrayList<>();

    for (final BugTrackEnvelopeItem newEnvelopeItem : envelope.getItems()) {
      newEnvelopeItems.add(newEnvelopeItem);
    }
    newEnvelopeItems.add(sessionItem);

    return new BugTrackEnvelope(envelope.getHeader(), newEnvelopeItems);
  }

  private boolean isValidEnvelope(final @NotNull BugTrackEnvelope envelope) {
    if (!envelope.getItems().iterator().hasNext()) {
      return false;
    }
    return true;
  }
}
