package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.clientreport.ClientReport;
import com.ciplnew.bugtracking.profilemeasurements.ProfileMeasurement;
import com.ciplnew.bugtracking.profilemeasurements.ProfileMeasurementValue;
import com.ciplnew.bugtracking.protocol.App;
import com.ciplnew.bugtracking.protocol.Browser;
import com.ciplnew.bugtracking.protocol.Contexts;
import com.ciplnew.bugtracking.protocol.DebugImage;
import com.ciplnew.bugtracking.protocol.DebugMeta;
import com.ciplnew.bugtracking.protocol.Device;
import com.ciplnew.bugtracking.protocol.Feedback;
import com.ciplnew.bugtracking.protocol.Geo;
import com.ciplnew.bugtracking.protocol.Gpu;
import com.ciplnew.bugtracking.protocol.MeasurementValue;
import com.ciplnew.bugtracking.protocol.Mechanism;
import com.ciplnew.bugtracking.protocol.Message;
import com.ciplnew.bugtracking.protocol.OperatingSystem;
import com.ciplnew.bugtracking.protocol.Request;
import com.ciplnew.bugtracking.protocol.SdkInfo;
import com.ciplnew.bugtracking.protocol.SdkVersion;
import com.ciplnew.bugtracking.protocol.BugTrackException;
import com.ciplnew.bugtracking.protocol.BugTrackPackage;
import com.ciplnew.bugtracking.protocol.BugTrackRuntime;
import com.ciplnew.bugtracking.protocol.BugTrackSpan;
import com.ciplnew.bugtracking.protocol.BugTrackStackFrame;
import com.ciplnew.bugtracking.protocol.BugTrackStackTrace;
import com.ciplnew.bugtracking.protocol.BugTrackThread;
import com.ciplnew.bugtracking.protocol.BugTrackTransaction;
import com.ciplnew.bugtracking.protocol.User;
import com.ciplnew.bugtracking.protocol.ViewHierarchy;
import com.ciplnew.bugtracking.protocol.ViewHierarchyNode;
import com.ciplnew.bugtracking.rrweb.RRWebBreadcrumbEvent;
import com.ciplnew.bugtracking.rrweb.RRWebEventType;
import com.ciplnew.bugtracking.rrweb.RRWebInteractionEvent;
import com.ciplnew.bugtracking.rrweb.RRWebInteractionMoveEvent;
import com.ciplnew.bugtracking.rrweb.RRWebMetaEvent;
import com.ciplnew.bugtracking.rrweb.RRWebSpanEvent;
import com.ciplnew.bugtracking.rrweb.RRWebVideoEvent;
import com.ciplnew.bugtracking.util.Objects;
import java.io.BufferedOutputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The serializer class that uses manual JSON parsing with the help of vendored GSON reader/writer
 * classes.
 */
public final class JsonSerializer implements ISerializer {

  /** the UTF-8 Charset */
  @SuppressWarnings("CharsetObjectCanBeUsed")
  private static final Charset UTF_8 = Charset.forName("UTF-8");

  private static final int WRITER_BUFFER_SIZE = 512;

  /** the BugTrackOptions */
  private final @NotNull BugTrackOptions options;

  private final @NotNull Map<Class<?>, JsonDeserializer<?>> deserializersByClass;

  /**
   * All our custom deserializers need to be registered to be used with the deserializer instance. *
   */
  @SuppressWarnings("deprecation")
  public JsonSerializer(@NotNull BugTrackOptions options) {
    this.options = options;

    deserializersByClass = new HashMap<>();
    deserializersByClass.put(App.class, new App.Deserializer());
    deserializersByClass.put(Breadcrumb.class, new Breadcrumb.Deserializer());
    deserializersByClass.put(Browser.class, new Browser.Deserializer());
    deserializersByClass.put(Contexts.class, new Contexts.Deserializer());
    deserializersByClass.put(DebugImage.class, new DebugImage.Deserializer());
    deserializersByClass.put(DebugMeta.class, new DebugMeta.Deserializer());
    deserializersByClass.put(Device.class, new Device.Deserializer());
    deserializersByClass.put(
        Device.DeviceOrientation.class, new Device.DeviceOrientation.Deserializer());
    deserializersByClass.put(Feedback.class, new Feedback.Deserializer());
    deserializersByClass.put(Gpu.class, new Gpu.Deserializer());
    deserializersByClass.put(
        BugTrackStackTrace.InstructionAddressAdjustment.class,
        new BugTrackStackTrace.InstructionAddressAdjustment.Deserializer());
    deserializersByClass.put(MeasurementValue.class, new MeasurementValue.Deserializer());
    deserializersByClass.put(Mechanism.class, new Mechanism.Deserializer());
    deserializersByClass.put(Message.class, new Message.Deserializer());
    deserializersByClass.put(OperatingSystem.class, new OperatingSystem.Deserializer());
    deserializersByClass.put(ProfileChunk.class, new ProfileChunk.Deserializer());
    deserializersByClass.put(ProfileContext.class, new ProfileContext.Deserializer());
    deserializersByClass.put(ProfilingTraceData.class, new ProfilingTraceData.Deserializer());
    deserializersByClass.put(
        ProfilingTransactionData.class, new ProfilingTransactionData.Deserializer());
    deserializersByClass.put(ProfileMeasurement.class, new ProfileMeasurement.Deserializer());
    deserializersByClass.put(
        ProfileMeasurementValue.class, new ProfileMeasurementValue.Deserializer());
    deserializersByClass.put(Request.class, new Request.Deserializer());
    deserializersByClass.put(ReplayRecording.class, new ReplayRecording.Deserializer());
    deserializersByClass.put(RRWebBreadcrumbEvent.class, new RRWebBreadcrumbEvent.Deserializer());
    deserializersByClass.put(RRWebEventType.class, new RRWebEventType.Deserializer());
    deserializersByClass.put(RRWebInteractionEvent.class, new RRWebInteractionEvent.Deserializer());
    deserializersByClass.put(
        RRWebInteractionMoveEvent.class, new RRWebInteractionMoveEvent.Deserializer());
    deserializersByClass.put(RRWebMetaEvent.class, new RRWebMetaEvent.Deserializer());
    deserializersByClass.put(RRWebSpanEvent.class, new RRWebSpanEvent.Deserializer());
    deserializersByClass.put(RRWebVideoEvent.class, new RRWebVideoEvent.Deserializer());
    deserializersByClass.put(SdkInfo.class, new SdkInfo.Deserializer());
    deserializersByClass.put(SdkVersion.class, new SdkVersion.Deserializer());
    deserializersByClass.put(BugTrackEnvelopeHeader.class, new BugTrackEnvelopeHeader.Deserializer());
    deserializersByClass.put(
        BugTrackEnvelopeItemHeader.class, new BugTrackEnvelopeItemHeader.Deserializer());
    deserializersByClass.put(BugTrackEvent.class, new BugTrackEvent.Deserializer());
    deserializersByClass.put(BugTrackException.class, new BugTrackException.Deserializer());
    deserializersByClass.put(BugTrackItemType.class, new BugTrackItemType.Deserializer());
    deserializersByClass.put(BugTrackLevel.class, new BugTrackLevel.Deserializer());
    deserializersByClass.put(BugTrackLockReason.class, new BugTrackLockReason.Deserializer());
    deserializersByClass.put(BugTrackLogEvents.class, new BugTrackLogEvents.Deserializer());
    deserializersByClass.put(BugTrackMetricsEvents.class, new BugTrackMetricsEvents.Deserializer());
    deserializersByClass.put(BugTrackPackage.class, new BugTrackPackage.Deserializer());
    deserializersByClass.put(BugTrackRuntime.class, new BugTrackRuntime.Deserializer());
    deserializersByClass.put(BugTrackReplayEvent.class, new BugTrackReplayEvent.Deserializer());
    deserializersByClass.put(BugTrackSpan.class, new BugTrackSpan.Deserializer());
    deserializersByClass.put(BugTrackStackFrame.class, new BugTrackStackFrame.Deserializer());
    deserializersByClass.put(BugTrackStackTrace.class, new BugTrackStackTrace.Deserializer());
    deserializersByClass.put(
        BugTrackAppStartProfilingOptions.class, new BugTrackAppStartProfilingOptions.Deserializer());
    deserializersByClass.put(BugTrackThread.class, new BugTrackThread.Deserializer());
    deserializersByClass.put(BugTrackTransaction.class, new BugTrackTransaction.Deserializer());
    deserializersByClass.put(Session.class, new Session.Deserializer());
    deserializersByClass.put(SpanContext.class, new SpanContext.Deserializer());
    deserializersByClass.put(SpanId.class, new SpanId.Deserializer());
    deserializersByClass.put(SpanStatus.class, new SpanStatus.Deserializer());
    deserializersByClass.put(User.class, new User.Deserializer());
    deserializersByClass.put(Geo.class, new Geo.Deserializer());
    deserializersByClass.put(UserFeedback.class, new UserFeedback.Deserializer());
    deserializersByClass.put(ClientReport.class, new ClientReport.Deserializer());
    deserializersByClass.put(ViewHierarchyNode.class, new ViewHierarchyNode.Deserializer());
    deserializersByClass.put(ViewHierarchy.class, new ViewHierarchy.Deserializer());
  }

  // Deserialize

  @SuppressWarnings("unchecked")
  @Override
  public <T, R> @Nullable T deserializeCollection(
      @NotNull Reader reader,
      @NotNull Class<T> clazz,
      @Nullable JsonDeserializer<R> elementDeserializer) {
    try (JsonObjectReader jsonObjectReader = new JsonObjectReader(reader)) {
      if (Collection.class.isAssignableFrom(clazz)) {
        if (elementDeserializer == null) {
          // if the object has no known deserializer we do best effort and deserialize it as map
          return (T) jsonObjectReader.nextObjectOrNull();
        }

        return (T) jsonObjectReader.nextListOrNull(options.getLogger(), elementDeserializer);
      } else {
        return (T) jsonObjectReader.nextObjectOrNull();
      }
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, "Error when deserializing", e);
      return null;
    }
  }

  @SuppressWarnings("unchecked")
  @Override
  public <T> @Nullable T deserialize(@NotNull Reader reader, @NotNull Class<T> clazz) {
    try (JsonObjectReader jsonObjectReader = new JsonObjectReader(reader)) {
      JsonDeserializer<?> deserializer = deserializersByClass.get(clazz);
      if (deserializer != null) {
        Object object = deserializer.deserialize(jsonObjectReader, options.getLogger());
        return clazz.cast(object);
      } else if (isKnownPrimitive(clazz)) {
        return (T) jsonObjectReader.nextObjectOrNull();
      } else {
        return null; // No way to deserialize objects we don't know about.
      }
    } catch (Exception e) {
      options.getLogger().log(BugTrackLevel.ERROR, "Error when deserializing", e);
      return null;
    }
  }

  @Override
  public @Nullable BugTrackEnvelope deserializeEnvelope(@NotNull InputStream inputStream) {
    Objects.requireNonNull(inputStream, "The InputStream object is required.");
    try {
      return options.getEnvelopeReader().read(inputStream);
    } catch (IOException e) {
      options.getLogger().log(BugTrackLevel.ERROR, "Error deserializing envelope.", e);
      return null;
    }
  }

  // Serialize

  @Override
  public <T> void serialize(@NotNull T entity, @NotNull Writer writer) throws IOException {
    Objects.requireNonNull(entity, "The entity is required.");
    Objects.requireNonNull(writer, "The Writer object is required.");

    if (options.getLogger().isEnabled(BugTrackLevel.DEBUG)) {
      String serialized = serializeToString(entity, options.isEnablePrettySerializationOutput());
      options.getLogger().log(BugTrackLevel.DEBUG, "Serializing object: %s", serialized);
    }
    JsonObjectWriter jsonObjectWriter = new JsonObjectWriter(writer, options.getMaxDepth());
    jsonObjectWriter.value(options.getLogger(), entity);
    writer.flush();
  }

  /**
   * Serializes an envelope to an OutputStream
   *
   * @param envelope the envelope
   * @param outputStream will not be closed automatically
   * @throws Exception an exception
   */
  @Override
  public void serialize(@NotNull BugTrackEnvelope envelope, @NotNull OutputStream outputStream)
      throws Exception {
    Objects.requireNonNull(envelope, "The BugTrackEnvelope object is required.");
    Objects.requireNonNull(outputStream, "The Stream object is required.");

    // we do not want to close these as we would also close the stream that was passed in
    final BufferedOutputStream bufferedOutputStream = new BufferedOutputStream(outputStream);
    final Writer writer =
        new BufferedWriter(new OutputStreamWriter(bufferedOutputStream, UTF_8), WRITER_BUFFER_SIZE);

    try {
      envelope
          .getHeader()
          .serialize(new JsonObjectWriter(writer, options.getMaxDepth()), options.getLogger());
      writer.write("\n");

      for (final BugTrackEnvelopeItem item : envelope.getItems()) {
        try {
          // When this throws we don't write anything and continue with the next item.
          final byte[] data = item.getData();

          item.getHeader()
              .serialize(new JsonObjectWriter(writer, options.getMaxDepth()), options.getLogger());
          writer.write("\n");
          writer.flush();

          outputStream.write(data);

          writer.write("\n");
        } catch (Exception exception) {
          options
              .getLogger()
              .log(BugTrackLevel.ERROR, "Failed to create envelope item. Dropping it.", exception);
        }
      }
    } finally {
      writer.flush();
    }
  }

  @Override
  public @NotNull String serialize(@NotNull Map<String, Object> data) throws Exception {
    return serializeToString(data, false);
  }

  // Helper

  private @NotNull String serializeToString(Object object, boolean pretty) throws IOException {
    StringWriter stringWriter = new StringWriter();
    JsonObjectWriter jsonObjectWriter = new JsonObjectWriter(stringWriter, options.getMaxDepth());
    if (pretty) {
      jsonObjectWriter.setIndent("\t");
    }
    jsonObjectWriter.value(options.getLogger(), object);
    return stringWriter.toString();
  }

  private <T> boolean isKnownPrimitive(final @NotNull Class<T> clazz) {
    return clazz.isArray()
        || Collection.class.isAssignableFrom(clazz)
        || String.class.isAssignableFrom(clazz)
        || Map.class.isAssignableFrom(clazz);
  }
}
