package com.ciplnew.bugtracking.transport;

import static com.ciplnew.bugtracking.BugTrackLevel.DEBUG;
import static com.ciplnew.bugtracking.BugTrackLevel.ERROR;

import com.ciplnew.bugtracking.RequestDetails;
import com.ciplnew.bugtracking.BugTrackEnvelope;
import com.ciplnew.bugtracking.BugTrackEnvelopeItem;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackItemType;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.appradar.AppRadarEventConverter;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;

final class HttpConnection {

  @SuppressWarnings("CharsetObjectCanBeUsed")
  private static final Charset UTF_8 = Charset.forName("UTF-8");

  private final @Nullable Proxy proxy;
  private final @NotNull RequestDetails requestDetails;
  private final @NotNull BugTrackOptions options;
  private final @NotNull RateLimiter rateLimiter;

  /**
   * Constructs a new HTTP transport instance. Notably, the provided {@code requestUpdater} must set
   * the appropriate content encoding header for the {@link com.ciplnew.bugtracking.ISerializer} instance obtained
   * from the options.
   *
   * @param options bugtrack options to read the config from
   * @param requestDetails request details
   * @param rateLimiter rate limiter
   */
  public HttpConnection(
      final @NotNull BugTrackOptions options,
      final @NotNull RequestDetails requestDetails,
      final @NotNull RateLimiter rateLimiter) {
    this(options, requestDetails, AuthenticatorWrapper.getInstance(), rateLimiter);
  }

  HttpConnection(
      final @NotNull BugTrackOptions options,
      final @NotNull RequestDetails requestDetails,
      final @NotNull AuthenticatorWrapper authenticatorWrapper,
      final @NotNull RateLimiter rateLimiter) {
    this.requestDetails = requestDetails;
    this.options = options;
    this.rateLimiter = rateLimiter;

    this.proxy = resolveProxy(options.getProxy());

    if (proxy != null && options.getProxy() != null) {
      final String proxyUser = options.getProxy().getUser();
      final String proxyPassword = options.getProxy().getPass();
      final String proxyHost = options.getProxy().getHost();
      if (proxyUser != null && proxyPassword != null && proxyHost != null) {
        authenticatorWrapper.setDefault(
            new ProxyAuthenticator(proxyUser, proxyPassword, proxyHost));
      }
    }
  }

  private @Nullable Proxy resolveProxy(final @Nullable BugTrackOptions.Proxy optionsProxy) {
    Proxy proxy = null;
    if (optionsProxy != null) {
      final String port = optionsProxy.getPort();
      final String host = optionsProxy.getHost();
      if (port != null && host != null) {
        try {
          final @NotNull Proxy.Type type;
          if (optionsProxy.getType() != null) {
            type = optionsProxy.getType();
          } else {
            type = Proxy.Type.HTTP;
          }
          InetSocketAddress proxyAddr = new InetSocketAddress(host, Integer.parseInt(port));
          proxy = new Proxy(type, proxyAddr);
        } catch (NumberFormatException e) {
          options
              .getLogger()
              .log(
                  ERROR,
                  e,
                  "Failed to parse BugTrack Proxy port: "
                      + optionsProxy.getPort()
                      + ". Proxy is ignored");
        }
      }
    }
    return proxy;
  }

  @NotNull
  HttpURLConnection open() throws IOException {
    return (HttpURLConnection)
        (proxy == null
            ? requestDetails.getUrl().openConnection()
            : requestDetails.getUrl().openConnection(proxy));
  }

  /**
   * Create a HttpURLConnection connection Sets specific content-type if its an envelope or not
   *
   * @return the HttpURLConnection
   * @throws IOException if connection has a problem
   */
  private @NotNull HttpURLConnection createConnection() throws IOException {
    HttpURLConnection connection = open();

    for (Map.Entry<String, String> header : requestDetails.getHeaders().entrySet()) {
      connection.setRequestProperty(header.getKey(), header.getValue());
    }

    connection.setRequestMethod("POST");
    connection.setDoOutput(true);

    connection.setRequestProperty("Content-Type", "application/json");
    connection.setRequestProperty("Accept", "application/json");

    // https://stackoverflow.com/questions/52726909/java-io-ioexception-unexpected-end-of-stream-on-connection/53089882
    connection.setRequestProperty("Connection", "close");

    connection.setConnectTimeout(options.getConnectionTimeoutMillis());
    connection.setReadTimeout(options.getReadTimeoutMillis());

    if (connection instanceof HttpsURLConnection) {
      final HttpsURLConnection httpsConnection = (HttpsURLConnection) connection;
      final @Nullable SSLSocketFactory sslSocketFactory = options.getSslSocketFactory();
      httpsConnection.setSSLSocketFactory(
          DistrustedCertificates.wrap(
              sslSocketFactory != null ? sslSocketFactory : httpsConnection.getSSLSocketFactory()));
    }

    connection.connect();
    return connection;
  }

  public @NotNull TransportResult send(final @NotNull BugTrackEnvelope envelope) throws IOException {
    final BugTrackEvent event = firstErrorEvent(envelope);
    if (event == null) {
      options.getLogger().log(DEBUG, "Dropping non-error envelope; AppRadar stores error events only.");
      return TransportResult.success();
    }

    options.getSocketTagger().tagSockets();
    HttpURLConnection connection = null;
    TransportResult result = TransportResult.error();

    try {
      connection = createConnection();
      final byte[] body = AppRadarEventConverter.toJson(event).getBytes(StandardCharsets.UTF_8);
      try (final OutputStream outputStream = connection.getOutputStream()) {
        outputStream.write(body);
      }
      result = readAndLog(connection);
    } catch (Throwable e) {
      options
          .getLogger()
          .log(ERROR, e, "An exception occurred while submitting the event to AppRadar.");
      result = TransportResult.error();
    } finally {
      options.getSocketTagger().untagSockets();
    }
    return result;
  }

  private @Nullable BugTrackEvent firstErrorEvent(final @NotNull BugTrackEnvelope envelope) {
    for (final BugTrackEnvelopeItem item : envelope.getItems()) {
      if (item.getHeader().getType() != BugTrackItemType.Event) {
        continue;
      }
      try {
        final BugTrackEvent event = item.getEvent(options.getSerializer());
        if (event != null) {
          return event;
        }
      } catch (final Exception e) {
        options.getLogger().log(ERROR, e, "Failed to read captured error event.");
      }
    }
    return null;
  }

  /**
   * Read responde code, retry after header and its error stream if there are errors and log it
   *
   * @param connection the HttpURLConnection
   * @return TransportResult.success if responseCode is 200 or 202, otherwise TransportResult.error
   */
  private @NotNull TransportResult readAndLog(final @NotNull HttpURLConnection connection) {
    try {
      final int responseCode = connection.getResponseCode();

      updateRetryAfterLimits(connection, responseCode);

      if (!isSuccessfulResponseCode(responseCode)) {
        if (responseCode == 413) {
          options
              .getLogger()
              .log(
                  ERROR,
                  "Envelope was discarded by the server because it was too large."
                      + " Consider reducing the size of events, breadcrumbs, or attachments."
                      + " You can use the `BugTrackOptions.onOversizedEvent` callback"
                      + " to customize how oversized events are handled.");
        } else {
          options.getLogger().log(ERROR, "Request failed, API returned %s", responseCode);
        }
        // double check because call is expensive
        if (options.isDebug()) {
          final @NotNull String errorMessage = getErrorMessageFromStream(connection);
          // the error message may contain anything (including formatting symbols), so provide it as
          // an argument itself
          options.getLogger().log(ERROR, "%s", errorMessage);
        }

        return TransportResult.error(responseCode);
      }

      options.getLogger().log(DEBUG, "Event sent successfully.");

      return TransportResult.success();
    } catch (IOException e) {
      options.getLogger().log(ERROR, e, "Error reading and logging the response stream");
    } finally {
      closeAndDisconnect(connection);
    }
    return TransportResult.error();
  }

  /**
   * Read retry after headers and update the rate limit Dictionary
   *
   * @param connection the HttpURLConnection
   * @param responseCode the responseCode
   */
  public void updateRetryAfterLimits(
      final @NotNull HttpURLConnection connection, final int responseCode) {
    // seconds
    final String retryAfterHeader = connection.getHeaderField("Retry-After");

    // X-BugTrack-Rate-Limits looks like: seconds:categories:scope
    // it could have more than one scope so it looks like:
    // quota_limit, quota_limit, quota_limit

    // a real example: 50:transaction:key, 2700:default;error;security:organization
    // 50::key is also a valid case, it means no categories and it should apply to all of them
    final String bugtrackRateLimitHeader = connection.getHeaderField("X-BugTrack-Rate-Limits");
    rateLimiter.updateRetryAfterLimits(bugtrackRateLimitHeader, retryAfterHeader, responseCode);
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

  /**
   * Reads the error message from the error stream
   *
   * @param connection the HttpURLConnection
   * @return the error message or null if none
   */
  private @NotNull String getErrorMessageFromStream(final @NotNull HttpURLConnection connection) {
    try (final InputStream errorStream = connection.getErrorStream();
        final BufferedReader reader =
            new BufferedReader(new InputStreamReader(errorStream, UTF_8))) {
      final StringBuilder sb = new StringBuilder();
      String line;
      // ensure we do not add "\n" to the last line
      boolean first = true;
      while ((line = reader.readLine()) != null) {
        if (!first) {
          sb.append("\n");
        }
        sb.append(line);
        first = false;
      }
      return sb.toString();
    } catch (IOException e) {
      return "Failed to obtain error message while analyzing send failure.";
    }
  }

  /**
   * Returns if response code is a successful AppRadar ingest reply.
   *
   * @param responseCode the response code
   * @return true if it is 200 or 202
   */
  private boolean isSuccessfulResponseCode(final int responseCode) {
    return responseCode == 200 || responseCode == 202;
  }

  @TestOnly
  @Nullable
  Proxy getProxy() {
    return proxy;
  }
}
