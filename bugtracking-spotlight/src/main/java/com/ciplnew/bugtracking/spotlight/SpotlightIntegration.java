package com.ciplnew.bugtracking.spotlight;

import static com.ciplnew.bugtracking.BugTrackLevel.DEBUG;
import static com.ciplnew.bugtracking.BugTrackLevel.ERROR;
import static com.ciplnew.bugtracking.BugTrackLevel.WARNING;
import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.Integration;
import com.ciplnew.bugtracking.NoOpLogger;
import com.ciplnew.bugtracking.NoOpBugTrackExecutorService;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import com.ciplnew.bugtracking.BugTrackExecutorService;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.util.Platform;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.concurrent.RejectedExecutionException;
import java.util.zip.GZIPOutputStream;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class SpotlightIntegration
    implements Integration, BugTrackOptions.BeforeEnvelopeCallback, Closeable {

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-spotlight", BuildConfig.VERSION_NAME);
  }

  private @Nullable BugTrackOptions options;
  private @NotNull ILogger logger = NoOpLogger.getInstance();
  private @NotNull IBugTrackExecutorService executorService = NoOpBugTrackExecutorService.getInstance();

  @Override
  public void register(@NotNull IScopes scopes, @NotNull BugTrackOptions options) {
    this.options = options;
    this.logger = options.getLogger();

    if (options.getBeforeEnvelopeCallback() == null && options.isEnableSpotlight()) {
      executorService = new BugTrackExecutorService(options);
      options.setBeforeEnvelopeCallback(this);
      logger.log(DEBUG, "SpotlightIntegration enabled.");
      addIntegrationToSdkVersion("Spotlight");
    } else {
      logger.log(
          DEBUG,
          "SpotlightIntegration is not enabled. "
              + "BeforeEnvelopeCallback is already set or spotlight is not enabled.");
    }
  }

  @Override
  @SuppressWarnings("FutureReturnValueIgnored")
  public void execute(final @NotNull BugTrackEnvelope envelope, final @Nullable Hint hint) {
    try {
      executorService.submit(() -> sendEnvelope(envelope));
    } catch (RejectedExecutionException e) {
      logger.log(WARNING, "Spotlight envelope submission rejected.", e);
    }
  }

  private void sendEnvelope(final @NotNull BugTrackEnvelope envelope) {
    try {
      if (options == null) {
        throw new IllegalArgumentException("BugTrackOptions are required to send envelopes.");
      }
      final String spotlightConnectionUrl = getSpotlightConnectionUrl();

      final HttpURLConnection connection = createConnection(spotlightConnectionUrl);
      try (final OutputStream outputStream = connection.getOutputStream();
          final GZIPOutputStream gzip = new GZIPOutputStream(outputStream)) {
        options.getSerializer().serialize(envelope, gzip);
      } catch (Throwable e) {
        logger.log(
            ERROR, "An exception occurred while submitting the envelope to the BugTrack server.", e);
      } finally {
        final int responseCode = connection.getResponseCode();
        logger.log(DEBUG, "Envelope sent to spotlight: %d", responseCode);
        closeAndDisconnect(connection);
      }
    } catch (final Exception e) {
      logger.log(ERROR, "An exception occurred while creating the connection to spotlight.", e);
    }
  }

  String getSpotlightConnectionUrl() {
    if (options != null && options.getSpotlightConnectionUrl() != null) {
      return options.getSpotlightConnectionUrl();
    }
    if (Platform.isAndroid()) {
      // developer machine should be the same across emulators
      // see https://developer.android.com/studio/run/emulator-networking.html
      return "http://10.0.2.2:8969/stream";
    } else {
      return "http://localhost:8969/stream";
    }
  }

  private @NotNull HttpURLConnection createConnection(final @NotNull String url) throws Exception {

    final @NotNull HttpURLConnection connection =
        (HttpURLConnection) URI.create(url).toURL().openConnection();

    connection.setReadTimeout(1000);
    connection.setConnectTimeout(1000);
    connection.setRequestMethod("POST");
    connection.setDoOutput(true);

    connection.setRequestProperty("Content-Encoding", "gzip");
    connection.setRequestProperty("Content-Type", "application/x-bugtracking-envelope");
    connection.setRequestProperty("Accept", "application/json");

    // https://stackoverflow.com/questions/52726909/java-io-ioexception-unexpected-end-of-stream-on-connection/53089882
    connection.setRequestProperty("Connection", "close");

    connection.connect();
    return connection;
  }

  /**
   * Closes the Response stream and disconnect the connection
   *
   * @param connection the HttpURLConnection
   */
  private void closeAndDisconnect(final @NotNull HttpURLConnection connection) {
    try {
      connection.getInputStream().close();
    } catch (IOException ignored) {
      // connection is already closed
    } finally {
      connection.disconnect();
    }
  }

  @Override
  public void close() throws IOException {
    executorService.close(0);
    if (options != null && options.getBeforeEnvelopeCallback() == this) {
      options.setBeforeEnvelopeCallback(null);
    }
  }
}
