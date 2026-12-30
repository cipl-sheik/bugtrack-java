package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.context.Context;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ISpan;
import com.ciplnew.bugtracking.protocol.MeasurementValue;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.TransactionNameSource;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface IOtelSpanWrapper extends ISpan {

  void setTransactionName(@NotNull String name);

  void setTransactionName(@NotNull String name, @NotNull TransactionNameSource nameSource);

  @ApiStatus.Internal
  @Nullable
  TransactionNameSource getTransactionNameSource();

  @ApiStatus.Internal
  @Nullable
  String getTransactionName();

  @NotNull
  BugTrackId getTraceId();

  @NotNull
  Map<String, Object> getData();

  @NotNull
  Map<String, MeasurementValue> getMeasurements();

  @Nullable
  Boolean isProfileSampled();

  @ApiStatus.Internal
  @NotNull
  IScopes getScopes();

  @ApiStatus.Internal
  @NotNull
  Map<String, String> getTags();

  @NotNull
  Context storeInContext(Context context);

  @ApiStatus.Internal
  @Nullable
  Attributes getOpenTelemetrySpanAttributes();
}
