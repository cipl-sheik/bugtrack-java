package com.ciplnew.bugtracking.util;

import com.ciplnew.bugtracking.HybridSdkApi;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import java.util.List;
import java.util.Properties;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@HybridSdkApi
@ApiStatus.Internal
public final class DebugMetaPropertiesApplier {

  public static @NotNull String DEBUG_META_PROPERTIES_FILENAME = "bugtrack-debug-meta.properties";

  public static void apply(
      final @NotNull BugTrackOptions options, final @Nullable List<Properties> debugMetaProperties) {
    if (debugMetaProperties != null) {
      applyToOptions(options, debugMetaProperties);
      applyBuildTool(options, debugMetaProperties);
      applyDistributionOptions(options, debugMetaProperties);
    }
  }

  public static void applyToOptions(
      final @NotNull BugTrackOptions options, final @Nullable List<Properties> debugMetaProperties) {
    if (debugMetaProperties != null) {
      applyBundleIds(options, debugMetaProperties);
      applyProguardUuid(options, debugMetaProperties);
    }
  }

  private static void applyBundleIds(
      final @NotNull BugTrackOptions options, final @NotNull List<Properties> debugMetaProperties) {
    if (options.getBundleIds().isEmpty()) {
      for (Properties properties : debugMetaProperties) {
        final @Nullable String bundleIdStrings = properties.getProperty("com.ciplnew.bugtracking.bundle-ids");
        options.getLogger().log(BugTrackLevel.DEBUG, "Bundle IDs found: %s", bundleIdStrings);
        if (bundleIdStrings != null) {
          final @NotNull String[] bundleIds = bundleIdStrings.split(",", -1);
          for (final String bundleId : bundleIds) {
            options.addBundleId(bundleId);
          }
        }
      }
    }
  }

  private static void applyProguardUuid(
      final @NotNull BugTrackOptions options, final @NotNull List<Properties> debugMetaProperties) {
    if (options.getProguardUuid() == null) {
      for (Properties properties : debugMetaProperties) {
        final @Nullable String proguardUuid = getProguardUuid(properties);
        if (proguardUuid != null) {
          options.getLogger().log(BugTrackLevel.DEBUG, "Proguard UUID found: %s", proguardUuid);
          options.setProguardUuid(proguardUuid);
          break;
        }
      }
    }
  }

  private static void applyBuildTool(
      final @NotNull BugTrackOptions options, @NotNull List<Properties> debugMetaProperties) {
    for (Properties properties : debugMetaProperties) {
      final @Nullable String buildTool = getBuildTool(properties);
      if (buildTool != null) {
        @Nullable String buildToolVersion = getBuildToolVersion(properties);
        if (buildToolVersion == null) {
          buildToolVersion = "unknown";
        }
        options
            .getLogger()
            .log(
                BugTrackLevel.DEBUG, "Build tool found: %s, version %s", buildTool, buildToolVersion);
        BugTrackIntegrationPackageStorage.getInstance().addPackage(buildTool, buildToolVersion);
        break;
      }
    }
  }

  public static @Nullable String getProguardUuid(final @NotNull Properties debugMetaProperties) {
    return debugMetaProperties.getProperty("com.ciplnew.bugtracking.ProguardUuids");
  }

  public static @Nullable String getBuildTool(final @NotNull Properties debugMetaProperties) {
    return debugMetaProperties.getProperty("com.ciplnew.bugtracking.build-tool");
  }

  public static @Nullable String getBuildToolVersion(
      final @NotNull Properties debugMetaProperties) {
    return debugMetaProperties.getProperty("com.ciplnew.bugtracking.build-tool-version");
  }

  private static void applyDistributionOptions(
      final @NotNull BugTrackOptions options, final @NotNull List<Properties> debugMetaProperties) {
    for (Properties properties : debugMetaProperties) {
      final @Nullable String orgSlug = getDistributionOrgSlug(properties);
      final @Nullable String projectSlug = getDistributionProjectSlug(properties);
      final @Nullable String orgAuthToken = getDistributionAuthToken(properties);
      final @Nullable String buildConfiguration = getDistributionBuildConfiguration(properties);
      final @Nullable String installGroupsOverride =
          getDistributionInstallGroupsOverride(properties);

      if (orgSlug != null
          || projectSlug != null
          || orgAuthToken != null
          || buildConfiguration != null
          || installGroupsOverride != null) {
        final @NotNull BugTrackOptions.DistributionOptions distributionOptions =
            options.getDistribution();

        if (orgSlug != null && !orgSlug.isEmpty() && distributionOptions.orgSlug.isEmpty()) {
          options.getLogger().log(BugTrackLevel.DEBUG, "Distribution org slug found: %s", orgSlug);
          distributionOptions.orgSlug = orgSlug;
        }

        if (projectSlug != null
            && !projectSlug.isEmpty()
            && distributionOptions.projectSlug.isEmpty()) {
          options
              .getLogger()
              .log(BugTrackLevel.DEBUG, "Distribution project slug found: %s", projectSlug);
          distributionOptions.projectSlug = projectSlug;
        }

        if (orgAuthToken != null
            && !orgAuthToken.isEmpty()
            && distributionOptions.orgAuthToken.isEmpty()) {
          options.getLogger().log(BugTrackLevel.DEBUG, "Distribution org auth token found");
          distributionOptions.orgAuthToken = orgAuthToken;
        }

        if (buildConfiguration != null
            && !buildConfiguration.isEmpty()
            && distributionOptions.buildConfiguration == null) {
          options
              .getLogger()
              .log(
                  BugTrackLevel.DEBUG,
                  "Distribution build configuration found: %s",
                  buildConfiguration);
          distributionOptions.buildConfiguration = buildConfiguration;
        }

        if (installGroupsOverride != null
            && !installGroupsOverride.isEmpty()
            && distributionOptions.installGroupsOverride == null) {
          final @NotNull String[] groups = installGroupsOverride.split(",", -1);
          final @NotNull List<String> groupList = new java.util.ArrayList<>();
          for (final String group : groups) {
            final String trimmedGroup = group.trim();
            if (!trimmedGroup.isEmpty()) {
              groupList.add(trimmedGroup);
            }
          }
          if (!groupList.isEmpty()) {
            options
                .getLogger()
                .log(
                    BugTrackLevel.DEBUG, "Distribution install groups override found: %s", groupList);
            distributionOptions.installGroupsOverride = groupList;
          }
        }

        // We only process the first properties file that contains distribution options
        // to maintain consistency with other properties like proguardUuid
        break;
      }
    }
  }

  private static @Nullable String getDistributionOrgSlug(
      final @NotNull Properties debugMetaProperties) {
    return debugMetaProperties.getProperty("com.ciplnew.bugtracking.distribution.org-slug");
  }

  private static @Nullable String getDistributionProjectSlug(
      final @NotNull Properties debugMetaProperties) {
    return debugMetaProperties.getProperty("com.ciplnew.bugtracking.distribution.project-slug");
  }

  private static @Nullable String getDistributionAuthToken(
      final @NotNull Properties debugMetaProperties) {
    return debugMetaProperties.getProperty("com.ciplnew.bugtracking.distribution.auth-token");
  }

  private static @Nullable String getDistributionBuildConfiguration(
      final @NotNull Properties debugMetaProperties) {
    return debugMetaProperties.getProperty("com.ciplnew.bugtracking.distribution.build-configuration");
  }

  private static @Nullable String getDistributionInstallGroupsOverride(
      final @NotNull Properties debugMetaProperties) {
    return debugMetaProperties.getProperty("com.ciplnew.bugtracking.distribution.install-groups-override");
  }
}
