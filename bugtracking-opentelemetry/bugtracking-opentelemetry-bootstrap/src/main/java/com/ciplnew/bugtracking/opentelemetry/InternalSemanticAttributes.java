package com.ciplnew.bugtracking.opentelemetry;

import io.opentelemetry.api.common.AttributeKey;
import org.jetbrains.annotations.ApiStatus;

@ApiStatus.Internal
public final class InternalSemanticAttributes {
  public static final AttributeKey<Boolean> SAMPLED = AttributeKey.booleanKey("bugtracking.sampled");
  public static final AttributeKey<Double> SAMPLE_RATE =
      AttributeKey.doubleKey("bugtracking.sample_rate");
  public static final AttributeKey<Double> SAMPLE_RAND =
      AttributeKey.doubleKey("bugtracking.sample_rand");
  public static final AttributeKey<Boolean> PARENT_SAMPLED =
      AttributeKey.booleanKey("bugtracking.parent_sampled");
  public static final AttributeKey<Boolean> PROFILE_SAMPLED =
      AttributeKey.booleanKey("bugtracking.profile_sampled");
  public static final AttributeKey<Double> PROFILE_SAMPLE_RATE =
      AttributeKey.doubleKey("bugtracking.profile_sample_rate");
  public static final AttributeKey<Boolean> IS_REMOTE_PARENT =
      AttributeKey.booleanKey("bugtracking.is_remote_parent");
  public static final AttributeKey<String> BAGGAGE = AttributeKey.stringKey("bugtracking.baggage");
  public static final AttributeKey<Boolean> BAGGAGE_MUTABLE =
      AttributeKey.booleanKey("bugtracking.baggage_mutable");
}
