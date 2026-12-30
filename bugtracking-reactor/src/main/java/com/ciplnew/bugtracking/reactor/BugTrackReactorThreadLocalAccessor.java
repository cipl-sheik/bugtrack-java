package com.ciplnew.bugtracking.reactor;

import io.micrometer.context.ThreadLocalAccessor;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.NoOpScopes;
import com.ciplnew.bugtracking.BugTrack;

public final class BugTrackReactorThreadLocalAccessor implements ThreadLocalAccessor<IScopes> {

  public static final String KEY = "bugtracking-scopes";

  @Override
  public Object key() {
    return KEY;
  }

  @Override
  public IScopes getValue() {
    return BugTrack.getCurrentScopes(false);
  }

  @Override
  public void setValue(IScopes value) {
    BugTrack.setCurrentScopes(value);
  }

  @Override
  @SuppressWarnings("deprecation")
  public void reset() {
    BugTrack.setCurrentScopes(NoOpScopes.getInstance());
  }
}
