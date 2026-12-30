package com.ciplnew.bugtracking.samples.console;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.autoconfigure.AutoConfiguredOpenTelemetrySdk;
import com.ciplnew.bugtracking.*;
import com.ciplnew.bugtracking.clientreport.DiscardReason;
import com.ciplnew.bugtracking.opentelemetry.otlp.OpenTelemetryOtlpEventProcessor;
import com.ciplnew.bugtracking.protocol.Message;
import com.ciplnew.bugtracking.protocol.User;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class Main {

  private static long numberOfDiscardedSpansDueToOverflow = 0;

  public static void main(String[] args) throws InterruptedException {
    // Configure OpenTelemetry SDK with BugTrack OTLP propagator
    AutoConfiguredOpenTelemetrySdk.builder()
        .setResultAsGlobal()
        .addPropertiesSupplier(() -> {
          final Map<String, String> properties = new HashMap<>();
          properties.put("otel.logs.exporter", "none");
          properties.put("otel.metrics.exporter", "none");
          // OTLP traces exporter configuration
          properties.put("otel.traces.exporter", "otlp,logging");
          properties.put(
              "otel.exporter.otlp.traces.endpoint",
              "https://o447951.ingest.us.bugtracking.io/api/5428563/integration/otlp/v1/traces");
          properties.put("otel.exporter.otlp.traces.protocol", "http/protobuf");
          properties.put(
              "otel.exporter.otlp.traces.headers",
              "x-bugtracking-auth=bugtracking bugtracking_key=502f25099c204a2fbf4cb16edc5975d1");
          properties.put("otel.propagators", "tracecontext,baggage,bugtracking");
          return properties;
        })
        .build();

    BugTrack.init(options -> {
      // NOTE: Replace the test DSN below with YOUR OWN DSN to see the events from this app in
      // your BugTrack project/dashboard
      options.setEnableExternalConfiguration(true);
      options.setDsn("https://502f25099c204a2fbf4cb16edc5975d1@o447951.ingest.bugtracking.io/5428563");

      // All events get assigned to the release. See more at
      // https://docs.bugtracking.io/workflow/releases/
      options.setRelease("com.ciplnew.bugtracking.samples.console@3.0.0+1");

      // Link BugTrack events to OpenTelemetry spans
      options.addEventProcessor(new OpenTelemetryOtlpEventProcessor());

      // Modifications to event before it goes out. Could replace the event altogether
      options.setBeforeSend((event, hint) -> {
        // Drop an event altogether:
        if (event.getTag("SomeTag") != null) {
          return null;
        }
        return event;
      });

      options.setBeforeSendTransaction((transaction, hint) -> {
        // Drop a transaction:
        if (transaction.getTag("SomeTransactionTag") != null) {
          return null;
        }

        return transaction;
      });

      // Allows inspecting and modifying, returning a new or simply rejecting (returning null)
      options.setBeforeBreadcrumb((breadcrumb, hint) -> {
        // Don't add breadcrumbs with message containing:
        if (breadcrumb.getMessage() != null && breadcrumb.getMessage().contains("bad breadcrumb")) {
          return null;
        }
        return breadcrumb;
      });

      // Record data being discarded, including the reason, type of data, and the number of
      // items dropped
      options.setOnDiscard((reason, category, number) -> {
        // Only record the number of lost spans due to overflow conditions
        if ((reason.equals(DiscardReason.CACHE_OVERFLOW)
                || reason.equals(DiscardReason.QUEUE_OVERFLOW))
            && category.equals(DataCategory.Span)) {
          numberOfDiscardedSpansDueToOverflow += number;
        }
      });

      // Configure the background worker which sends events to bugtracking:
      // Wait up to 5 seconds before shutdown while there are events to send.
      options.setShutdownTimeoutMillis(5000);

      // Enable SDK logging with Debug level
      options.setDebug(true);
      // To change the verbosity, use:
      // By default it's DEBUG.
      // options.setDiagnosticLevel(BugTrackLevel.ERROR);
      // A good option to have SDK debug log in prod is to use only level ERROR here.

      // Exclude frames from some packages from being "inApp" so are hidden by default in BugTrack
      // UI:
      options.addInAppExclude("org.jboss");

      // Include frames from our package
      options.addInAppInclude("com.ciplnew.bugtracking.samples");

      // Performance configuration options
      // Set what percentage of traces should be collected
      //          options.setTracesSampleRate(1.0); // set 0.5 to send 50% of traces

      // Determine traces sample rate based on the sampling context
      //          options.setTracesSampler(
      //              context -> {
      //                // only 10% of transactions with "/product" prefix will be collected
      //                if (!context.getTransactionContext().getName().startsWith("/products"))
      // {
      //                  return 0.1;
      //                } else {
      //                  return 0.5;
      //                }
      //              });

      options.getLogs().setEnabled(true);
    });

    BugTrack.addBreadcrumb(
        "A 'bad breadcrumb' that will be rejected because of 'BeforeBreadcrumb callback above.'");

    // Data added to the root scope (no PushScope called up to this point)
    // The modifications done here will affect all events sent and will propagate to child scopes.
    BugTrack.configureScope(scope -> {
      scope.addEventProcessor(new SomeEventProcessor());

      scope.setExtra("SomeExtraInfo", "Some value for extra info");
    });

    // Configures a scope which is only valid within the callback
    BugTrack.withScope(scope -> {
      scope.setLevel(BugTrackLevel.FATAL);
      scope.setTransaction("main");

      // This message includes the data set to the scope in this block:
      BugTrack.captureMessage("Fatal message!");
    });

    // Only data added to the scope on `configureScope` above is included.
    BugTrack.captureMessage("Some warning!", BugTrackLevel.WARNING);

    BugTrack.addFeatureFlag("my-feature-flag", true);

    captureMetrics();

    // Sending exception:
    Exception exception = new RuntimeException("Some error!");
    BugTrack.captureException(exception);

    // An event with breadcrumb and user data
    BugTrackEvent evt = new BugTrackEvent();
    Message msg = new Message();
    msg.setMessage("Detailed event");
    evt.setMessage(msg);
    evt.addBreadcrumb("Breadcrumb directly to the event");
    User user = new User();
    user.setUsername("some@user");
    evt.setUser(user);
    // Group all events with the following fingerprint:
    evt.setFingerprints(Collections.singletonList("NewClientDebug"));
    evt.setLevel(BugTrackLevel.DEBUG);
    BugTrack.captureEvent(evt);

    int count = 10;
    for (int i = 0; i < count; i++) {
      String messageContent = "%d of %d items we'll wait to flush to BugTrack!";
      Message message = new Message();
      message.setMessage(messageContent);
      message.setFormatted(String.format(messageContent, i, count));
      BugTrackEvent event = new BugTrackEvent();
      event.setMessage(message);

      final Hint hint = new Hint();
      hint.set("level", BugTrackLevel.DEBUG);
      BugTrack.captureEvent(event, hint);
    }

    // Create an OpenTelemetry span that will be linked to the BugTrack trace
    Span otelSpan =
        GlobalOpenTelemetry.get()
            .getTracer("demoTracer", "1.0.0")
            .spanBuilder("otelSpan")
            .startSpan();
    try (Scope innerScope = otelSpan.makeCurrent()) {
      otelSpan.setAttribute("otel-attribute", "attribute-value");

      // Every BugTrackEvent reported during the execution of the transaction or a span, will have
      // trace
      // context attached
      BugTrack.captureMessage("this message is connected to the outerSpan");

      BugTrack.logger().error("Some error log message");
      BugTrack.metrics().count("invocations");

      otelSpan.setStatus(StatusCode.OK);
    } finally {
      otelSpan.end();
    }

    // All events that have not been sent yet are being flushed on JVM exit. Events can be also
    // flushed manually:
    // BugTrack.close();
  }

  private static void captureMetrics() {
    BugTrack.metrics().count("countMetric");
    BugTrack.metrics().gauge("gaugeMetric", 5.0);
    BugTrack.metrics().distribution("distributionMetric", 7.0);
  }

  private static class SomeEventProcessor implements EventProcessor {
    @Override
    public BugTrackEvent process(BugTrackEvent event, Hint hint) {
      // Here you can modify the event as you need
      if (event.getLevel() != null && event.getLevel().ordinal() > BugTrackLevel.INFO.ordinal()) {
        event.addBreadcrumb(new Breadcrumb("Processed by " + SomeEventProcessor.class));
      }

      return event;
    }
  }
}
