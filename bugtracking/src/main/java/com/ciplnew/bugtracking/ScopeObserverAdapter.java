package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.protocol.Contexts;
import com.ciplnew.bugtracking.protocol.Request;
import com.ciplnew.bugtracking.protocol.BugTrackId;
import com.ciplnew.bugtracking.protocol.User;
import java.util.Collection;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class ScopeObserverAdapter implements IScopeObserver {
  @Override
  public void setUser(@Nullable User user) {}

  @Override
  public void addBreadcrumb(@NotNull Breadcrumb crumb) {}

  @Override
  public void setBreadcrumbs(@NotNull Collection<Breadcrumb> breadcrumbs) {}

  @Override
  public void setTag(@NotNull String key, @NotNull String value) {}

  @Override
  public void removeTag(@NotNull String key) {}

  @Override
  public void setTags(@NotNull Map<String, @NotNull String> tags) {}

  @Override
  public void setExtra(@NotNull String key, @NotNull String value) {}

  @Override
  public void removeExtra(@NotNull String key) {}

  @Override
  public void setExtras(@NotNull Map<String, @NotNull Object> extras) {}

  @Override
  public void setRequest(@Nullable Request request) {}

  @Override
  public void setFingerprint(@NotNull Collection<String> fingerprint) {}

  @Override
  public void setLevel(@Nullable BugTrackLevel level) {}

  @Override
  public void setEnvironment(@Nullable String environment) {}

  @Override
  public void setContexts(@NotNull Contexts contexts) {}

  @Override
  public void setTransaction(@Nullable String transaction) {}

  @Override
  public void setTrace(@Nullable SpanContext spanContext, @NotNull IScope scope) {}

  @Override
  public void setReplayId(@NotNull BugTrackId replayId) {}

  @Override
  public void addAttachment(@NotNull Attachment attachment) {}

  @Override
  public void clearAttachments() {}
}
