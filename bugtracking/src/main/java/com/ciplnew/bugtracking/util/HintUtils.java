package com.ciplnew.bugtracking.util;

import static com.ciplnew.bugtracking.TypeCheckHint.BUGTRACK_CAPTURE_FAILED;
import static com.ciplnew.bugtracking.TypeCheckHint.BUGTRACK_DART_SDK_NAME;
import static com.ciplnew.bugtracking.TypeCheckHint.BUGTRACK_DOTNET_SDK_NAME;
import static com.ciplnew.bugtracking.TypeCheckHint.BUGTRACK_EVENT_DROP_REASON;
import static com.ciplnew.bugtracking.TypeCheckHint.BUGTRACK_IS_FROM_HYBRID_SDK;
import static com.ciplnew.bugtracking.TypeCheckHint.BUGTRACK_JAVASCRIPT_SDK_NAME;
import static com.ciplnew.bugtracking.TypeCheckHint.BUGTRACK_TYPE_CHECK_HINT;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.HybridSdkApi;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.hints.ApplyScopeData;
import com.ciplnew.bugtracking.hints.Backfillable;
import com.ciplnew.bugtracking.hints.Cached;
import com.ciplnew.bugtracking.hints.EventDropReason;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Util class dealing with Hint as not to pollute the Hint API with internal functionality */
@HybridSdkApi
@ApiStatus.Internal
public final class HintUtils {

  private HintUtils() {}

  public static void setIsFromHybridSdk(final @NotNull Hint hint, final @NotNull String sdkName) {
    if (sdkName.startsWith(BUGTRACK_JAVASCRIPT_SDK_NAME)
        || sdkName.startsWith(BUGTRACK_DART_SDK_NAME)
        || sdkName.startsWith(BUGTRACK_DOTNET_SDK_NAME)) {
      hint.set(BUGTRACK_IS_FROM_HYBRID_SDK, true);
    }
  }

  public static boolean isFromHybridSdk(final @NotNull Hint hint) {
    return Boolean.TRUE.equals(hint.getAs(BUGTRACK_IS_FROM_HYBRID_SDK, Boolean.class));
  }

  public static void setEventDropReason(
      final @NotNull Hint hint, final @NotNull EventDropReason eventDropReason) {
    hint.set(BUGTRACK_EVENT_DROP_REASON, eventDropReason);
  }

  @Nullable
  public static EventDropReason getEventDropReason(final @NotNull Hint hint) {
    return hint.getAs(BUGTRACK_EVENT_DROP_REASON, EventDropReason.class);
  }

  /**
   * Marks the event as not captured because of a technical failure, as opposed to being dropped on
   * purpose. Callers that keep an event around for a later attempt use this to tell the two apart:
   * an empty event id alone does not, because almost every drop also returns one.
   */
  public static void setCaptureFailed(final @Nullable Hint hint) {
    if (hint != null) {
      hint.set(BUGTRACK_CAPTURE_FAILED, true);
    }
  }

  public static boolean isCaptureFailed(final @NotNull Hint hint) {
    return Boolean.TRUE.equals(hint.getAs(BUGTRACK_CAPTURE_FAILED, Boolean.class));
  }

  public static Hint createWithTypeCheckHint(Object typeCheckHint) {
    Hint hint = new Hint();
    setTypeCheckHint(hint, typeCheckHint);
    return hint;
  }

  public static void setTypeCheckHint(@NotNull Hint hint, Object typeCheckHint) {
    hint.set(BUGTRACK_TYPE_CHECK_HINT, typeCheckHint);
  }

  public static @Nullable Object getBugTrackSdkHint(@NotNull Hint hint) {
    return hint.get(BUGTRACK_TYPE_CHECK_HINT);
  }

  public static boolean hasType(@NotNull Hint hint, @NotNull Class<?> clazz) {
    final Object bugtrackSdkHint = getBugTrackSdkHint(hint);
    return clazz.isInstance(bugtrackSdkHint);
  }

  public static <T> void runIfDoesNotHaveType(
      @NotNull Hint hint, @NotNull Class<T> clazz, BugTrackNullableConsumer<Object> lambda) {
    runIfHasType(
        hint,
        clazz,
        ignored -> {},
        (value, clazz2) -> {
          lambda.accept(value);
        });
  }

  public static <T> void runIfHasType(
      @NotNull Hint hint, @NotNull Class<T> clazz, BugTrackConsumer<T> lambda) {
    runIfHasType(hint, clazz, lambda, (value, clazz2) -> {});
  }

  public static <T> void runIfHasTypeLogIfNot(
      @NotNull Hint hint, @NotNull Class<T> clazz, ILogger logger, BugTrackConsumer<T> lambda) {
    runIfHasType(
        hint,
        clazz,
        lambda,
        (bugtrackSdkHint, expectedClass) -> {
          LogUtils.logNotInstanceOf(expectedClass, bugtrackSdkHint, logger);
        });
  }

  @SuppressWarnings("unchecked")
  public static <T> void runIfHasType(
      @NotNull Hint hint,
      @NotNull Class<T> clazz,
      BugTrackConsumer<T> lambda,
      BugTrackHintFallback fallbackLambda) {
    Object bugtrackSdkHint = getBugTrackSdkHint(hint);
    if (hasType(hint, clazz) && bugtrackSdkHint != null) {
      lambda.accept((T) bugtrackSdkHint);
    } else {
      fallbackLambda.accept(bugtrackSdkHint, clazz);
    }
  }

  /**
   * Scope's data should be applied if: Hint is of the type ApplyScopeData or Hint is not Cached
   * (this includes a null hint)
   *
   * @return true if it should apply scope's data or false otherwise
   */
  public static boolean shouldApplyScopeData(@NotNull Hint hint) {
    return (!hasType(hint, Cached.class) && !hasType(hint, Backfillable.class))
        || hasType(hint, ApplyScopeData.class);
  }

  @FunctionalInterface
  public interface BugTrackConsumer<T> {
    void accept(@NotNull T t);
  }

  @FunctionalInterface
  public interface BugTrackNullableConsumer<T> {
    void accept(@Nullable T t);
  }

  @FunctionalInterface
  public interface BugTrackHintFallback {
    void accept(@Nullable Object bugtrackSdkHint, @NotNull Class<?> clazz);
  }
}
