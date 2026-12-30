package com.ciplnew.bugtracking.servlet.jakarta;

import static com.ciplnew.bugtracking.TypeCheckHint.SERVLET_REQUEST;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.Breadcrumb;
import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.IBugTrackLifecycleToken;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.util.LifecycleHelper;
import com.ciplnew.bugtracking.util.Objects;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletRequestEvent;
import jakarta.servlet.ServletRequestListener;
import jakarta.servlet.http.HttpServletRequest;
import org.jetbrains.annotations.NotNull;

/**
 * This request listener pushes a new scope into bugtrack that enriches a BugTrack event with the
 * details about the current request upon sending.
 */
@Open
public class BugTrackServletRequestListener implements ServletRequestListener {

  public static final String BUGTRACK_SCOPE_LIFECYCLE_TOKEN_KEY = "bugtrack-scope-lifecycle";

  private final IScopes scopes;

  public BugTrackServletRequestListener(@NotNull IScopes scopes) {
    this.scopes = Objects.requireNonNull(scopes, "scopes are required");
  }

  public BugTrackServletRequestListener() {
    this(ScopesAdapter.getInstance());
  }

  @Override
  public void requestDestroyed(@NotNull ServletRequestEvent servletRequestEvent) {
    final ServletRequest servletRequest = servletRequestEvent.getServletRequest();
    LifecycleHelper.close(servletRequest.getAttribute(BUGTRACK_SCOPE_LIFECYCLE_TOKEN_KEY));
  }

  @Override
  public void requestInitialized(@NotNull ServletRequestEvent servletRequestEvent) {
    final @NotNull IBugTrackLifecycleToken lifecycleToken =
        scopes.forkedScopes("BugTrackServletRequestListener").makeCurrent();

    final ServletRequest servletRequest = servletRequestEvent.getServletRequest();
    servletRequest.setAttribute(BUGTRACK_SCOPE_LIFECYCLE_TOKEN_KEY, lifecycleToken);
    if (servletRequest instanceof HttpServletRequest) {
      final HttpServletRequest httpRequest = (HttpServletRequest) servletRequest;

      final Hint hint = new Hint();
      hint.set(SERVLET_REQUEST, httpRequest);

      scopes.addBreadcrumb(
          Breadcrumb.http(httpRequest.getRequestURI(), httpRequest.getMethod()), hint);

      scopes.configureScope(scope -> {
        scope.addEventProcessor(
            new BugTrackRequestHttpServletRequestProcessor(httpRequest, scopes.getOptions()));
      });
    }
  }
}
