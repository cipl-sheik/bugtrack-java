package com.ciplnew.bugtracking.android.ndk;

import com.ciplnew.bugtracking.Attachment;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.DateUtils;
import com.ciplnew.bugtracking.IScope;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.ScopeObserverAdapter;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.SpanContext;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.ndk.INativeScope;
import com.ciplnew.bugtracking.ndk.NativeScope;
import com.ciplnew.bugtracking.protocol.User;
import com.ciplnew.bugtracking.util.Objects;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class NdkScopeObserver extends ScopeObserverAdapter {

  private final @NotNull BugTrackOptions options;
  private final @NotNull IBugTrackExecutorService executorService;
  private final @NotNull INativeScope nativeScope;

  /**
   * @deprecated reads the executor from the deprecated {@link BugTrackOptions#getExecutorService()};
   *     it will be removed in 9.0.
   */
  @Deprecated
  public NdkScopeObserver(final @NotNull BugTrackOptions options) {
    this(options, LegacyOptionsBridge.executorOf(options));
  }

  public NdkScopeObserver(
      final @NotNull BugTrackOptions options, final @NotNull IBugTrackExecutorService executorService) {
    this(options, executorService, new NativeScope());
  }

  NdkScopeObserver(
      final @NotNull BugTrackOptions options,
      final @NotNull IBugTrackExecutorService executorService,
      final @NotNull INativeScope nativeScope) {
    this.options = Objects.requireNonNull(options, "The BugTrackOptions object is required.");
    this.executorService =
        Objects.requireNonNull(executorService, "The executor service is required.");
    this.nativeScope = Objects.requireNonNull(nativeScope, "The NativeScope object is required.");
  }

  @Override
  public void setUser(final @Nullable User user) {
    try {
      executorService.submit(() -> {
        if (user == null) {
          // remove user if its null
          nativeScope.removeUser();
        } else {
          nativeScope.setUser(
              user.getId(), user.getEmail(), user.getIpAddress(), user.getUsername());
        }
      });
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync setUser has an error.");
    }
  }

  @Override
  public void setEnvironment(@Nullable String environment) {
    try {
      executorService.submit(() -> nativeScope.setEnvironment(environment));
    } catch (RejectedExecutionException e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync setEnvironment has an error.");
    }
  }

  @Override
  public void addBreadcrumb(final @NotNull Breadcrumb crumb) {
    try {
      executorService.submit(() -> {
        String level = null;
        if (crumb.getLevel() != null) {
          level = crumb.getLevel().name().toLowerCase(Locale.ROOT);
        }
        final String timestamp = DateUtils.getTimestamp(crumb.getTimestamp());

        String data = null;
        try {
          final Map<String, Object> dataRef = crumb.getData();
          if (!dataRef.isEmpty()) {
            data = options.getSerializer().serialize(dataRef);
          }
        } catch (Throwable e) {
          options.getLogger().log(BugTrackLevel.ERROR, e, "Breadcrumb data is not serializable.");
        }

        nativeScope.addBreadcrumb(
            level, crumb.getMessage(), crumb.getCategory(), crumb.getType(), timestamp, data);
      });
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync addBreadcrumb has an error.");
    }
  }

  @Override
  public void setTag(final @NotNull String key, final @NotNull String value) {
    try {
      executorService.submit(() -> nativeScope.setTag(key, value));
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync setTag(%s) has an error.", key);
    }
  }

  @Override
  public void removeTag(final @NotNull String key) {
    try {
      executorService.submit(() -> nativeScope.removeTag(key));
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync removeTag(%s) has an error.", key);
    }
  }

  @Override
  public void setExtra(final @NotNull String key, final @NotNull String value) {
    try {
      executorService.submit(() -> nativeScope.setExtra(key, value));
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync setExtra(%s) has an error.", key);
    }
  }

  @Override
  public void removeExtra(final @NotNull String key) {
    try {
      executorService.submit(() -> nativeScope.removeExtra(key));
    } catch (Throwable e) {
      options
          .getLogger()
          .log(BugTrackLevel.ERROR, e, "Scope sync removeExtra(%s) has an error.", key);
    }
  }

  @Override
  public void setTrace(@Nullable SpanContext spanContext, @NotNull IScope scope) {
    if (spanContext == null) {
      return;
    }

    try {
      executorService.submit(() ->
          nativeScope.setTrace(
              spanContext.getTraceId().toString(), spanContext.getSpanId().toString()));
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync setTrace failed.");
    }
  }

  @Override
  public void addAttachment(final @NotNull Attachment attachment) {
    final String pathname = attachment.getPathname();
    if (pathname != null) {
      try {
        executorService.submit(() -> nativeScope.addAttachment(pathname));
      } catch (Throwable e) {
        options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync addAttachment has an error.");
      }
      return;
    }

    final byte[] bytes = attachment.getBytes();
    if (bytes != null) {
      final String filename = attachment.getFilename();
      try {
        executorService.submit(() -> nativeScope.addAttachmentBytes(bytes, filename));
      } catch (Throwable e) {
        options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync addAttachment has an error.");
      }
      return;
    }

    options
        .getLogger()
        .log(BugTrackLevel.DEBUG, "Scope sync addAttachment skips attachment without path or bytes.");
  }

  @Override
  public void clearAttachments() {
    try {
      executorService.submit(() -> nativeScope.clearAttachments());
    } catch (Throwable e) {
      options.getLogger().log(BugTrackLevel.ERROR, e, "Scope sync clearAttachments has an error.");
    }
  }
}
