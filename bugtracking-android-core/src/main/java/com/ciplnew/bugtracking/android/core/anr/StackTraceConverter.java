package com.ciplnew.bugtracking.android.core.anr;

import com.ciplnew.bugtracking.protocol.BugTrackStackFrame;
import com.ciplnew.bugtracking.protocol.profiling.BugTrackProfile;
import com.ciplnew.bugtracking.protocol.profiling.BugTrackSample;
import com.ciplnew.bugtracking.protocol.profiling.BugTrackThreadMetadata;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Converts a list of {@link AnrStackTrace} objects captured during ANR detection into a {@link
 * BugTrackProfile} object suitable for profiling telemetry.
 *
 * <p>This converter handles:
 *
 * <ul>
 *   <li>Converting {@link StackTraceElement} to {@link BugTrackStackFrame}
 *   <li>Deduplicating frames based on their signature
 *   <li>Building stack references using frame indices
 *   <li>Creating samples with timestamps
 *   <li>Populating thread metadata
 * </ul>
 */
@ApiStatus.Internal
public final class StackTraceConverter {

  private static final String MAIN_THREAD_ID = "0";
  private static final String MAIN_THREAD_NAME = "main";

  /**
   * Timestamp offset used with synthetic ANR profile samples. (Currently 33 ms.)
   *
   * <p>Places the synthetic sample halfway to the next ANR polling tick.
   */
  private static final double SYNTHETIC_SAMPLE_OFFSET_SECONDS =
      (AnrProfilingIntegration.POLLING_INTERVAL_MS / 2.0d) / 1000.0d;

  /**
   * Converts a list of {@link AnrStackTrace} objects to a {@link BugTrackProfile}.
   *
   * @param anrProfile The ANR Profile
   * @return a populated BugTrackProfile with deduped frames and samples
   */
  @NotNull
  public static BugTrackProfile convert(final @NotNull AnrProfile anrProfile) {
    final @NotNull List<AnrStackTrace> anrStackTraces = anrProfile.stacks;

    final @NotNull BugTrackProfile profile = new BugTrackProfile();
    final @NotNull List<BugTrackStackFrame> frames = new ArrayList<>();
    final @NotNull Map<String, Integer> frameSignatureToIndex = new HashMap<>();
    final @NotNull List<List<Integer>> stacks = new ArrayList<>();
    final @NotNull Map<String, Integer> stackSignatureToIndex = new HashMap<>();

    for (final @NotNull AnrStackTrace anrStackTrace : anrStackTraces) {
      final @NotNull StackTraceElement[] stackElements = anrStackTrace.stack;
      final @NotNull List<Integer> frameIndices = new ArrayList<>();
      for (final @NotNull StackTraceElement element : stackElements) {
        final @NotNull String frameSignature = createFrameSignature(element);
        @Nullable Integer frameIndex = frameSignatureToIndex.get(frameSignature);
        if (frameIndex == null) {
          frameIndex = frames.size();
          frames.add(createBugTrackStackFrame(element));
          frameSignatureToIndex.put(frameSignature, frameIndex);
        }
        frameIndices.add(frameIndex);
      }

      final @NotNull String stackSignature = createStackSignature(frameIndices);
      @Nullable Integer stackIndex = stackSignatureToIndex.get(stackSignature);

      if (stackIndex == null) {
        stackIndex = stacks.size();
        stacks.add(new ArrayList<>(frameIndices));
        stackSignatureToIndex.put(stackSignature, stackIndex);
      }

      final @NotNull BugTrackSample sample = new BugTrackSample();
      sample.setTimestamp(anrStackTrace.timestampMs / 1000.0); // Convert ms to seconds
      sample.setStackId(stackIndex);
      sample.setThreadId(MAIN_THREAD_ID);

      profile.getSamples().add(sample);
    }

    // Relay will reject ANR profiles with only one sample, even though they're still useful.
    // (Relay's policy was defined with continuous profiles in mind, before ANR profiles were a
    // thing.) If we only have one sample, synthesize another that only differs in its timestamp.
    if (profile.getSamples().size() == 1) {
      final @NotNull BugTrackSample originalSample = profile.getSamples().get(0);
      final @NotNull BugTrackSample syntheticSample = createSyntheticSample(originalSample);
      profile.getSamples().add(syntheticSample);
    }

    profile.setFrames(frames);
    profile.setStacks(stacks);

    final @NotNull BugTrackThreadMetadata threadMetadata = new BugTrackThreadMetadata();
    threadMetadata.setName(MAIN_THREAD_NAME);
    threadMetadata.setPriority(Thread.NORM_PRIORITY);

    final @NotNull Map<String, BugTrackThreadMetadata> threadMetadataMap =
        Collections.singletonMap(MAIN_THREAD_ID, threadMetadata);
    profile.setThreadMetadata(threadMetadataMap);

    return profile;
  }

  /**
   * Creates a unique signature for a StackTraceElement to identify duplicate frames.
   *
   * @param element the stack trace element
   * @return a signature string representing this frame
   */
  @NotNull
  private static String createFrameSignature(@NotNull StackTraceElement element) {
    return element.getClassName()
        + "#"
        + element.getMethodName()
        + "#"
        + element.getFileName()
        + "#"
        + element.getLineNumber();
  }

  /**
   * Creates a unique signature for a stack (list of frame indices) to identify duplicate stacks.
   *
   * @param frameIndices the list of frame indices
   * @return a signature string representing this stack
   */
  @NotNull
  private static String createStackSignature(@NotNull List<Integer> frameIndices) {
    final @NotNull StringBuilder sb = new StringBuilder();
    for (Integer index : frameIndices) {
      if (sb.length() > 0) {
        sb.append(",");
      }
      sb.append(index);
    }
    return sb.toString();
  }

  /**
   * Converts a {@link StackTraceElement} to a {@link BugTrackStackFrame}.
   *
   * @param element the stack trace element
   * @return a BugTrackStackFrame populated with available information
   */
  @NotNull
  private static BugTrackStackFrame createBugTrackStackFrame(@NotNull StackTraceElement element) {
    final @NotNull BugTrackStackFrame frame = new BugTrackStackFrame();
    frame.setFilename(element.getFileName());
    frame.setFunction(element.getMethodName());
    frame.setModule(element.getClassName());
    frame.setLineno(element.getLineNumber() > 0 ? element.getLineNumber() : null);
    if (element.isNativeMethod()) {
      frame.setNative(true);
    }
    return frame;
  }

  /**
   * Creates a {@link BugTrackSample} identical to {@code originalSample}, save that its timestamp is
   * advanced by {@link #SYNTHETIC_SAMPLE_OFFSET_SECONDS}.
   *
   * <p>Lets us produce a plausible synthetic sample without misleading the user about the ANR's
   * actual duration or cause.
   */
  @NotNull
  private static BugTrackSample createSyntheticSample(@NotNull BugTrackSample originalSample) {
    final @NotNull BugTrackSample syntheticSample = new BugTrackSample(originalSample);
    syntheticSample.setTimestamp(originalSample.getTimestamp() + SYNTHETIC_SAMPLE_OFFSET_SECONDS);
    return syntheticSample;
  }
}
