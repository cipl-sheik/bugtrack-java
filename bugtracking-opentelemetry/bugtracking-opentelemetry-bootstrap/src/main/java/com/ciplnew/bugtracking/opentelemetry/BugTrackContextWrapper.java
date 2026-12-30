package com.ciplnew.bugtracking.opentelemetry;

import static com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_SCOPES_KEY;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.ContextKey;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.BugTrack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class BugTrackContextWrapper implements Context {

  private final @NotNull Context delegate;

  private BugTrackContextWrapper(final @NotNull Context delegate) {
    this.delegate = delegate;
  }

  @Override
  public <V> V get(final @NotNull ContextKey<V> contextKey) {
    return delegate.get(contextKey);
  }

  @Override
  public <V> Context with(final @NotNull ContextKey<V> contextKey, V v) {
    final @NotNull Context modifiedContext = delegate.with(contextKey, v);

    if (isOpentelemetrySpan(contextKey)) {
      return forkCurrentScope(modifiedContext);
    } else {
      return new BugTrackContextWrapper(modifiedContext);
    }
  }

  private <V> boolean isOpentelemetrySpan(final @NotNull ContextKey<V> contextKey) {
    return "opentelemetry-trace-span-key".equals(contextKey.toString());
  }

  private static @NotNull Context forkCurrentScope(final @NotNull Context context) {
    final @Nullable IOtelSpanWrapper bugtrackingSpan = getCurrentSpanFromGlobalStorage(context);
    final @Nullable IScopes spanScopes = bugtrackingSpan == null ? null : bugtrackingSpan.getScopes();
    final @NotNull IScopes forkedScopes = forkCurrentScopeInternal(context, spanScopes);
    if (bugtrackingSpan != null) {
      forkedScopes.setActiveSpan(bugtrackingSpan);
    }
    if (forkedScopes.isNoOp()) {
      return context;
    } else {
      return context.with(BUGTRACK_SCOPES_KEY, forkedScopes);
    }
  }

  private static @NotNull IScopes forkCurrentScopeInternal(
      final @NotNull Context context, final @Nullable IScopes spanScopes) {
    final @Nullable IScopes scopesInContext = context.get(BUGTRACK_SCOPES_KEY);

    if (scopesInContext != null && spanScopes != null) {
      if (scopesInContext.isAncestorOf(spanScopes)) {
        return spanScopes.forkedCurrentScope("contextwrapper.spanancestor");
      }
    }

    if (scopesInContext != null) {
      return scopesInContext.forkedCurrentScope("contextwrapper.scopeincontext");
    }

    if (spanScopes != null) {
      return spanScopes.forkedCurrentScope("contextwrapper.spanscope");
    }

    return BugTrack.forkedRootScopes("contextwrapper.fallback");
  }

  private static @Nullable IOtelSpanWrapper getCurrentSpanFromGlobalStorage(
      final @NotNull Context context) {
    @Nullable final Span span = Span.fromContextOrNull(context);

    if (span != null) {
      final @Nullable IOtelSpanWrapper bugtrackingSpan =
          BugTrackWeakSpanStorage.getInstance().getBugTrackSpan(span.getSpanContext());
      return bugtrackingSpan;
    }

    return null;
  }

  public static @NotNull BugTrackContextWrapper wrap(final @NotNull Context context) {
    // we have to fork here because the first time we get to wrap a context it may already have a
    // span and a scope
    return new BugTrackContextWrapper(forkCurrentScope(context));
  }

  @Override
  public String toString() {
    return delegate.toString();
  }
}
