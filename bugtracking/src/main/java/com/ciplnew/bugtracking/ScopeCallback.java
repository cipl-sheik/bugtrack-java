package com.ciplnew.bugtracking;

import org.jetbrains.annotations.NotNull;

public interface ScopeCallback {
  void run(@NotNull IScope scope);
}
