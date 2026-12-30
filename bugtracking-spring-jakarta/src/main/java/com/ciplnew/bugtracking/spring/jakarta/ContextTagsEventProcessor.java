package com.ciplnew.bugtracking.spring.jakarta;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.BugTrackEvent;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor;
import com.ciplnew.bugtracking.util.CollectionUtils;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.MDC;

/**
 * Attaches context tags defined in {@link BugTrackOptions#getContextTags()} from {@link MDC} to
 * {@link BugTrackEvent#getTags()}.
 */
public final class ContextTagsEventProcessor implements BugTrackEventProcessor {
  private final BugTrackOptions options;

  public ContextTagsEventProcessor(final @NotNull BugTrackOptions options) {
    this.options = options;
  }

  @Override
  public @NotNull BugTrackEvent process(@NotNull BugTrackEvent event, @Nullable Hint hint) {
    final Map<String, String> contextMap = MDC.getCopyOfContextMap();
    if (contextMap != null) {
      final Map<String, String> mdcProperties =
          CollectionUtils.filterMapEntries(contextMap, entry -> entry.getValue() != null);
      if (!mdcProperties.isEmpty() && !options.getContextTags().isEmpty()) {
        for (final String contextTag : options.getContextTags()) {
          // if mdc tag is listed in BugTrackOptions, apply as event tag
          if (mdcProperties.containsKey(contextTag)) {
            event.setTag(contextTag, mdcProperties.get(contextTag));
          }
        }
      }
    }
    return event;
  }

  @Override
  public @Nullable Long getOrder() {
    return 14000L;
  }
}
