package com.ciplnew.bugtracking.spring;

import com.ciplnew.bugtracking.protocol.User;
import org.jetbrains.annotations.Nullable;

/**
 * Out of the box Spring integration configures single {@link BugTrackUserProvider} - {@link
 * HttpServletRequestBugTrackUserProvider}.
 */
@FunctionalInterface
public interface BugTrackUserProvider {
  @Nullable
  User provideUser();
}
