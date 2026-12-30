package com.ciplnew.bugtracking.util;

import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.Scopes;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * A util for printing the scopes chain from passed in scopes all the way up to its initial
 * ancestor.
 *
 * <p>It walks up the parents of each scopes instance until it reaches a parent of null. The scopes
 * without a parent are the ones created in BugTrack.init.
 */
@ApiStatus.Internal
public final class ScopesUtil {

  public static void printScopesChain(final @Nullable IScopes scopes) {
    System.out.println("==========================================");
    System.out.println("=============== v Scopes v ===============");
    System.out.println("==========================================");

    printScopesChainInternal(scopes);

    System.out.println("==========================================");
    System.out.println("=============== ^ Scopes ^ ===============");
    System.out.println("==========================================");
  }

  @SuppressWarnings({"ObjectToString", "deprecation"})
  private static void printScopesChainInternal(final @Nullable IScopes someScopes) {
    if (someScopes != null) {
      if (someScopes instanceof Scopes) {
        Scopes scopes = (Scopes) someScopes;
        String info =
            String.format(
                "%-25s {g=%-25s, i=%-25s, c=%-25s} [%s]",
                scopes,
                scopes.getGlobalScope(),
                scopes.getIsolationScope(),
                scopes.getScope(),
                scopes.getCreator());
        System.out.println(info);
        printScopesChainInternal(someScopes.getParentScopes());
      } else if (someScopes instanceof ScopesAdapter
          || someScopes instanceof com.ciplnew.bugtracking.HubAdapter) {
        printScopesChainInternal(BugTrack.getCurrentScopes());
      } else if (someScopes instanceof com.ciplnew.bugtracking.HubScopesWrapper) {
        com.ciplnew.bugtracking.HubScopesWrapper wrapper = (com.ciplnew.bugtracking.HubScopesWrapper) someScopes;
        printScopesChainInternal(wrapper.getScopes());
      } else {
        System.out.println("Hit unhandled Scopes class" + someScopes.getClass());
      }
    } else {
      System.out.println("-");
    }
  }
}
