package com.ciplnew.bugtracking.opentelemetry;

import static com.ciplnew.bugtracking.opentelemetry.BugTrackOtelKeys.BUGTRACK_SCOPES_KEY;

import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IScopesStorage;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
@SuppressWarnings("MustBeClosedChecker")
public final class OtelContextScopesStorage implements IScopesStorage {

  @Override
  public void init() {
    /*
     * We're currently overriding the storage mechanism to allow for cleanup of non closed OTel
     * scopes. These happen when using e.g. BugTrack static API due to getCurrentScopes() invoking
     * Context.makeCurrent and then ignoring the returned lifecycle token (OTel Scope). After fixing
     * the classloader problem (bugtracking bootstrap dependency is currently in agent classloader) we
     * can revisit and try again to set the storage instead of overriding it in the wrapper. We
     * should try to use OTels StorageProvider mechanism instead.
     */
    //    ContextStorage.addWrapper((storage) -> new BugTrackContextStorage(storage));
    //    ContextStorage.addWrapper(
    //        (storage) -> new BugTrackContextStorage(new BugTrackOtelThreadLocalStorage()));
  }

  @Override
  public @NotNull IBugTrackLifecycleToken set(@Nullable IScopes scopes) {
    final Context context = Context.current();
    final @NotNull Scope otelScope = context.with(BUGTRACK_SCOPES_KEY, scopes).makeCurrent();
    return new OtelStorageToken(otelScope);
  }

  @Override
  public @Nullable IScopes get() {
    final Context context = Context.current();
    return context.get(BUGTRACK_SCOPES_KEY);
  }

  @Override
  public void close() {}
}
