package com.ciplnew.bugtracking;

/**
 * Marker interface for event processors that process events that have to be backfilled, i.e.
 * currently stored in-memory data (like Scope or BugTrackOptions) is irrelevant, because the event
 * happened in the past.
 *
 * <p>SDK-owned implementations must also implement {@link
 * com.ciplnew.bugtracking.internal.eventprocessor.BugTrackEventProcessor}.
 */
public interface BackfillingEventProcessor extends EventProcessor {}
