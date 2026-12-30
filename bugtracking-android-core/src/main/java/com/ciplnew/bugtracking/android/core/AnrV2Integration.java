package com.ciplnew.bugtracking.android.core;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import com.ciplnew.bugtracking.Attachment;
import com.ciplnew.bugtracking.DateUtils;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.android.core.cache.AndroidEnvelopeCache;
import com.ciplnew.bugtracking.android.core.internal.threaddump.Lines;
import com.ciplnew.bugtracking.android.core.internal.threaddump.ThreadDumpParser;
import com.ciplnew.bugtracking.android.core.internal.util.NativeEventUtils;
import com.ciplnew.bugtracking.hints.AbnormalExit;
import com.ciplnew.bugtracking.hints.Backfillable;
import com.ciplnew.bugtracking.hints.BlockingFlushHint;
import com.ciplnew.bugtracking.internal.InternalIntegration;
import com.ciplnew.bugtracking.internal.InternalServices;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.protocol.ArtContext;
import com.ciplnew.bugtracking.protocol.DebugImage;
import com.ciplnew.bugtracking.protocol.DebugMeta;
import com.ciplnew.bugtracking.protocol.Message;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.BugTrackThread;
import com.ciplnew.bugtracking.util.HintUtils;
import com.ciplnew.bugtracking.util.Objects;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.List;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressLint("NewApi") // we check this in AnrIntegrationFactory
public final class AnrV2Integration implements InternalIntegration, Closeable {

  private final @NotNull Context context;
  private @Nullable BugTrackAndroidOptions options;

  public AnrV2Integration(final @NotNull Context context) {
    this.context = ContextUtils.getApplicationContext(context);
  }

  /**
   * @deprecated the SDK registers this integration with its internal services; registering it
   *     without them will stop working in 9.0.
   */
  @Deprecated
  @Override
  public void register(@NotNull IScopes scopes, @NotNull BugTrackOptions options) {
    register(scopes, options, LegacyOptionsBridge.servicesOf(options));
  }

  @Override
  @SuppressLint("NewApi") // we do the check in the AnrIntegrationFactory
  @SuppressWarnings("FutureReturnValueIgnored")
  public void register(
      final @NotNull IScopes scopes,
      final @NotNull BugTrackOptions options,
      final @NotNull InternalServices services) {
    this.options =
        Objects.requireNonNull(
            (options instanceof BugTrackAndroidOptions) ? (BugTrackAndroidOptions) options : null,
            "BugTrackAndroidOptions is required");

    this.options
        .getLogger()
        .log(BugTrackLevel.DEBUG, "AnrIntegration enabled: %s", this.options.isAnrEnabled());

    if (this.options.getCacheDirPath() == null) {
      this.options
          .getLogger()
          .log(BugTrackLevel.INFO, "Cache dir is not set, unable to process ANRs");
      return;
    }

    if (this.options.isAnrEnabled()) {
      try {
        services
            .getExecutorService()
            .submit(
                new ApplicationExitInfoHistoryDispatcher(
                    context,
                    scopes,
                    this.options,
                    options.getEnvelopeDiskCache(),
                    new AnrV2Policy(this.options)));
      } catch (Throwable e) {
        options.getLogger().log(BugTrackLevel.DEBUG, "Failed to start ANR processor.", e);
      }
      options.getLogger().log(BugTrackLevel.DEBUG, "AnrV2Integration installed.");
      addIntegrationToSdkVersion("AnrV2");
    }
  }

  @Override
  public void close() throws IOException {
    if (options != null) {
      options.getLogger().log(BugTrackLevel.DEBUG, "AnrV2Integration removed.");
    }
  }

  private static final class AnrV2Policy
      implements ApplicationExitInfoHistoryDispatcher.ApplicationExitInfoPolicy {

    private final @NotNull BugTrackAndroidOptions options;

    AnrV2Policy(final @NotNull BugTrackAndroidOptions options) {
      this.options = options;
    }

    @Override
    public @NotNull String getLabel() {
      return "ANR";
    }

    @Override
    public boolean matches(final @NotNull ApplicationExitInfo exitInfo) {
      return exitInfo.getReason() == ApplicationExitInfo.REASON_ANR;
    }

    @Override
    public boolean shouldReportHistorical() {
      return options.isReportHistoricalAnrs();
    }

    @Override
    public @Nullable Long getLastReportedTimestamp() {
      return AndroidEnvelopeCache.lastReportedAnr(options);
    }

    @Override
    public void markReported(final long timestamp) {
      AndroidEnvelopeCache.markAnrReported(options, timestamp);
    }

    @Override
    public @Nullable ApplicationExitInfoHistoryDispatcher.Report buildReport(
        final @NotNull ApplicationExitInfo exitInfo, final boolean shouldEnrich) {
      final long anrTimestamp = exitInfo.getTimestamp();
      final boolean isBackground =
          exitInfo.getImportance() != ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;

      final ParseResult result = parseThreadDump(exitInfo, isBackground);
      if (result.type == ParseResult.Type.NO_DUMP) {
        options
            .getLogger()
            .log(
                BugTrackLevel.WARNING,
                "Not reporting ANR event as there was no thread dump for the ANR %s",
                exitInfo.toString());
        return null;
      }
      final AnrV2Hint anrHint =
          new AnrV2Hint(
              options.getFlushTimeoutMillis(),
              options.getLogger(),
              anrTimestamp,
              shouldEnrich,
              isBackground);

      final Hint hint = HintUtils.createWithTypeCheckHint(anrHint);

      final BugTrackEvent event = new BugTrackEvent();
      if (result.type == ParseResult.Type.ERROR) {
        final Message bugtrackMessage = new Message();
        bugtrackMessage.setFormatted(
            "BugTrack Android SDK failed to parse system thread dump for "
                + "this ANR. We recommend enabling [BugTrackOptions.isAttachAnrThreadDump] option "
                + "to attach the thread dump as plain text and report this issue on GitHub.");
        event.setMessage(bugtrackMessage);
      } else if (result.type == ParseResult.Type.DUMP) {
        event.setThreads(result.threads);
        if (result.debugImages != null) {
          final DebugMeta debugMeta = new DebugMeta();
          debugMeta.setImages(result.debugImages);
          event.setDebugMeta(debugMeta);
        }
        if (result.artContext != null) {
          event.getContexts().setArt(result.artContext);
        }
      }
      event.setLevel(BugTrackLevel.FATAL);
      event.setTimestamp(DateUtils.getDateTime(anrTimestamp));

      if (options.isAttachAnrThreadDump()) {
        if (result.dump != null) {
          hint.setThreadDump(Attachment.fromThreadDump(result.dump));
        }
      }

      return new ApplicationExitInfoHistoryDispatcher.Report(event, hint, anrHint);
    }

    private @NotNull ParseResult parseThreadDump(
        final @NotNull ApplicationExitInfo exitInfo, final boolean isBackground) {
      final byte[] dump;

      try (final InputStream trace = exitInfo.getTraceInputStream()) {
        if (trace == null) {
          return new ParseResult(ParseResult.Type.NO_DUMP);
        }
        dump = NativeEventUtils.readBytes(trace);
      } catch (Throwable e) {
        options.getLogger().log(BugTrackLevel.WARNING, "Failed to read ANR thread dump", e);
        return new ParseResult(ParseResult.Type.NO_DUMP);
      }

      try (final BufferedReader reader =
          new BufferedReader(new InputStreamReader(new ByteArrayInputStream(dump)))) {
        final Lines lines = Lines.readLines(reader);

        final ThreadDumpParser threadDumpParser = new ThreadDumpParser(options, isBackground);
        threadDumpParser.parse(lines);

        final @NotNull List<BugTrackThread> threads = threadDumpParser.getThreads();
        final @NotNull List<DebugImage> debugImages = threadDumpParser.getDebugImages();
        final @Nullable ArtContext artContext = threadDumpParser.getArtContext();

        if (threads.isEmpty()) {
          // if the list is empty this means the system failed to capture a proper thread dump of
          // the android threads, and only contains kernel-level threads and statuses, those ANRs
          // are not actionable and neither they are reported by Google Play Console, so we just
          // fall back to not reporting them
          return new ParseResult(ParseResult.Type.NO_DUMP);
        }
        return new ParseResult(ParseResult.Type.DUMP, dump, threads, debugImages, artContext);
      } catch (Throwable e) {
        options.getLogger().log(BugTrackLevel.WARNING, "Failed to parse ANR thread dump", e);
        return new ParseResult(ParseResult.Type.ERROR, dump);
      }
    }
  }

  @ApiStatus.Internal
  public static final class AnrV2Hint extends BlockingFlushHint
      implements Backfillable, AbnormalExit {

    private final long timestamp;

    private final boolean shouldEnrich;

    private final boolean isBackgroundAnr;

    public AnrV2Hint(
        final long flushTimeoutMillis,
        final @NotNull ILogger logger,
        final long timestamp,
        final boolean shouldEnrich,
        final boolean isBackgroundAnr) {
      super(flushTimeoutMillis, logger);
      this.timestamp = timestamp;
      this.shouldEnrich = shouldEnrich;
      this.isBackgroundAnr = isBackgroundAnr;
    }

    @Override
    public boolean ignoreCurrentThread() {
      return false;
    }

    @NotNull
    @Override
    public Long timestamp() {
      return timestamp;
    }

    @Override
    public boolean shouldEnrich() {
      return shouldEnrich;
    }

    @Override
    public String mechanism() {
      return isBackgroundAnr ? "anr_background" : "anr_foreground";
    }

    @Override
    public boolean isFlushable(@Nullable BugTrackId eventId) {
      return true;
    }

    @Override
    public void setFlushable(@NotNull BugTrackId eventId) {}
  }

  static final class ParseResult {

    enum Type {
      DUMP,
      NO_DUMP,
      ERROR
    }

    final Type type;
    final @Nullable byte[] dump;
    final @Nullable List<BugTrackThread> threads;
    final @Nullable List<DebugImage> debugImages;
    final @Nullable ArtContext artContext;

    ParseResult(final @NotNull Type type) {
      this.type = type;
      this.dump = null;
      this.threads = null;
      this.debugImages = null;
      this.artContext = null;
    }

    ParseResult(final @NotNull Type type, final byte[] dump) {
      this.type = type;
      this.dump = dump;
      this.threads = null;
      this.debugImages = null;
      this.artContext = null;
    }

    ParseResult(
        final @NotNull Type type,
        final byte[] dump,
        final @Nullable List<BugTrackThread> threads,
        final @Nullable List<DebugImage> debugImages,
        final @Nullable ArtContext artContext) {
      this.type = type;
      this.dump = dump;
      this.threads = threads;
      this.debugImages = debugImages;
      this.artContext = artContext;
    }
  }
}
