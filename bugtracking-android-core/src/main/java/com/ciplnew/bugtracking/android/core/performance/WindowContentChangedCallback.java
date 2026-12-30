package com.ciplnew.bugtracking.android.core.performance;

import android.view.Window;
import com.ciplnew.bugtracking.android.core.internal.gestures.WindowCallbackAdapter;
import org.jetbrains.annotations.NotNull;

public final class WindowContentChangedCallback extends WindowCallbackAdapter {

  private final @NotNull Runnable callback;

  public WindowContentChangedCallback(
      final @NotNull Window.Callback delegate, final @NotNull Runnable callback) {
    super(delegate);
    this.callback = callback;
  }

  @Override
  public void onContentChanged() {
    super.onContentChanged();
    callback.run();
  }
}
