package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.HybridSdkApi;
import org.jetbrains.annotations.ApiStatus;

@HybridSdkApi
@ApiStatus.Internal
public enum NdkHandlerStrategy {
  BUGTRACK_HANDLER_STRATEGY_DEFAULT(0),
  BUGTRACK_HANDLER_STRATEGY_CHAIN_AT_START(1);

  private final int value;

  NdkHandlerStrategy(final int value) {
    this.value = value;
  }

  public int getValue() {
    return value;
  }
}
