package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.rrweb.RRWebEvent;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@HybridSdkApi
@ApiStatus.Internal
public interface ReplayBreadcrumbConverter {
  @Nullable
  RRWebEvent convert(@NotNull Breadcrumb breadcrumb);
}
