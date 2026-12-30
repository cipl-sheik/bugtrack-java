package com.ciplnew.bugtracking.samples.console;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.autoconfigure.AutoConfiguredOpenTelemetrySdk;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.EventProcessor;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.ITransaction;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.SpanStatus;
import com.ciplnew.bugtracking.protocol.Message;
import com.ciplnew.bugtracking.protocol.User;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class Main {

  public static void main(String[] args) throws InterruptedException {
    AutoConfiguredOpenTelemetrySdk.builder()
        .setResultAsGlobal()
        .addPropertiesSupplier(() -> {
          final Map<String, String> properties = new HashMap<>();
          properties.put("otel.logs.exporter", "none");
          properties.put("otel.metrics.exporter", "none");
          properties.put("otel.traces.exporter", "none");
          return properties;
        })
        .build();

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

    BugTrack.setAttribute("user.type", "admin");
    BugTrack.setAttribute("feature.version", 2);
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

    // Performance feature
    //
    // Transactions collect execution time of the piece of code that's executed between the start
    // and finish of transaction.
    ITransaction transaction = BugTrack.startTransaction("transaction name", "op");
    // Transactions can contain one or more Spans
    ISpan outerSpan = transaction.startChild("child");
    Thread.sleep(100);
    // Spans create a tree structure. Each span can have one ore more spans inside.
    ISpan innerSpan = outerSpan.startChild("jdbc", "select * from product where id = :id");
    innerSpan.setStatus(SpanStatus.OK);
    Thread.sleep(300);
    // Finish the span and mark the end time of the span execution.
    // Note: finishing spans does not send them to BugTrack
    innerSpan.finish();
    try (IBugTrackLifecycleToken outerScope = outerSpan.makeCurrent()) {
      Span otelSpan =
          GlobalOpenTelemetry.get()
              .getTracer("demoTracer", "1.0.0")
              .spanBuilder("otelSpan")
              .startSpan();
      try (Scope innerScope = otelSpan.makeCurrent()) {
        otelSpan.setAttribute("otel-attribute", "attribute-value");
        Thread.sleep(150);
        otelSpan.setStatus(StatusCode.OK);
      } finally {
        otelSpan.end();
      }
    }
    // Every BugTrackEvent reported during the execution of the transaction or a span, will have trace
    // context attached
    BugTrack.captureMessage("this message is connected to the outerSpan");
    outerSpan.finish();
    // marks transaction as finished and sends it together with all child spans to BugTrack
    transaction.finish();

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
