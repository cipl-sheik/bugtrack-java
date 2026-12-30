package com.ciplnew.bugtracking.android.core.internal.gestures;

import android.content.Context;
import android.view.MotionEvent;
import android.view.Window;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.SpanStatus;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class BugTrackWindowCallback extends WindowCallbackAdapter {

  private final @NotNull Window.Callback delegate;
  private final @NotNull BugTrackGestureListener gestureListener;
  private final @NotNull BugTrackGestureDetector gestureDetector;
  private final @Nullable BugTrackOptions options;
  private final @NotNull MotionEventObtainer motionEventObtainer;

  // When we can't be removed from the callback chain (see UserInteractionIntegration),
  // stopTracking() flips this so handleTouchEvent short-circuits.
  private volatile boolean inert;

  public BugTrackWindowCallback(
      final @NotNull Window.Callback delegate,
      final @NotNull Context context,
      final @NotNull BugTrackGestureListener gestureListener,
      final @Nullable BugTrackOptions options) {
    this(
        delegate,
        new BugTrackGestureDetector(context, gestureListener),
        gestureListener,
        options,
        new MotionEventObtainer() {});
  }

  BugTrackWindowCallback(
      final @NotNull Window.Callback delegate,
      final @NotNull BugTrackGestureDetector gestureDetector,
      final @NotNull BugTrackGestureListener gestureListener,
      final @Nullable BugTrackOptions options,
      final @NotNull MotionEventObtainer motionEventObtainer) {
    super(delegate);
    this.delegate = delegate;
    this.gestureListener = gestureListener;
    this.options = options;
    this.gestureDetector = gestureDetector;
    this.motionEventObtainer = motionEventObtainer;
  }

  @Override
  public boolean dispatchTouchEvent(final @Nullable MotionEvent motionEvent) {
    if (motionEvent != null) {
      final MotionEvent copy = motionEventObtainer.obtain(motionEvent);
      try {
        handleTouchEvent(copy);
      } catch (Throwable e) {
        if (options != null) {
          options.getLogger().log(BugTrackLevel.ERROR, "Error dispatching touch event", e);
        }
      } finally {
        copy.recycle();
      }
    }
    return super.dispatchTouchEvent(motionEvent);
  }

  private void handleTouchEvent(final @NotNull MotionEvent motionEvent) {
    if (inert) {
      return;
    }
    gestureDetector.onTouchEvent(motionEvent);
    int action = motionEvent.getActionMasked();
    if (action == MotionEvent.ACTION_UP) {
      gestureListener.onUp(motionEvent);
    }
  }

  public void stopTracking() {
    inert = true;
    gestureListener.stopTracing(SpanStatus.CANCELLED);
    gestureDetector.recycle();
  }

  public @NotNull Window.Callback getDelegate() {
    return delegate;
  }

  interface MotionEventObtainer {
    @NotNull
    default MotionEvent obtain(@NotNull MotionEvent origin) {
      return MotionEvent.obtain(origin);
    }
  }
}
