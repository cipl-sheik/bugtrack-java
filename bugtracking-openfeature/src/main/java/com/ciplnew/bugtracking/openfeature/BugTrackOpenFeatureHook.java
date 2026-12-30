package com.ciplnew.bugtracking.openfeature;

import static com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion;

import dev.openfeature.sdk.BooleanHook;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.FlagValueType;
import dev.openfeature.sdk.HookContext;
import com.ciplnew.bugtracking.IScopes;
import com.ciplnew.bugtracking.ScopesAdapter;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.BugTrackLevel;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.VisibleForTesting;

public final class BugTrackOpenFeatureHook implements BooleanHook {
  private final IScopes scopes;

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-openfeature", BuildConfig.VERSION_NAME);
  }

  public BugTrackOpenFeatureHook() {
    this(ScopesAdapter.getInstance());
    addPackageAndIntegrationInfo();
  }

  private void addPackageAndIntegrationInfo() {
    addIntegrationToSdkVersion("OpenFeature");
  }

  @VisibleForTesting
  BugTrackOpenFeatureHook(@NotNull IScopes scopes) {
    this.scopes = Objects.requireNonNull(scopes, "Scopes are required");
  }

  @Override
  public void after(
      final @Nullable HookContext<Boolean> context,
      final @Nullable FlagEvaluationDetails<Boolean> details,
      final @Nullable Map<String, Object> hints) {
    if (context == null || details == null) {
      return;
    }
    try {
      final @Nullable String flagKey = details.getFlagKey();
      final @Nullable FlagValueType type = context.getType();
      final @Nullable Object value = details.getValue();

      if (flagKey == null || type == null || value == null) {
        return;
      }

      if (!FlagValueType.BOOLEAN.equals(type)) {
        return;
      }

      if (!(value instanceof Boolean)) {
        return;
      }
      final @NotNull Boolean flagValue = (Boolean) value;

      scopes.addFeatureFlag(flagKey, flagValue);
    } catch (Exception e) {
      scopes
          .getOptions()
          .getLogger()
          .log(BugTrackLevel.ERROR, "Failed to capture feature flag evaluation", e);
    }
  }
}
