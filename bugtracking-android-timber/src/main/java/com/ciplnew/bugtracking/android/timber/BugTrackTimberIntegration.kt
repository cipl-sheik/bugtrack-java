package com.ciplnew.bugtracking.android.timber

import com.ciplnew.bugtracking.ILogger
import com.ciplnew.bugtracking.IScopes
import com.ciplnew.bugtracking.Integration
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage
import com.ciplnew.bugtracking.BugTrackLevel
import com.ciplnew.bugtracking.BugTrackLogLevel
import com.ciplnew.bugtracking.BugTrackOptions
import com.ciplnew.bugtracking.android.timber.BuildConfig.VERSION_NAME
import com.ciplnew.bugtracking.util.IntegrationUtils.addIntegrationToSdkVersion
import java.io.Closeable
import timber.log.Timber

/** BugTrack integration for Timber. */
public class BugTrackTimberIntegration(
  public val minEventLevel: BugTrackLevel = BugTrackLevel.ERROR,
  public val minBreadcrumbLevel: BugTrackLevel = BugTrackLevel.INFO,
  public val minLogsLevel: BugTrackLogLevel = BugTrackLogLevel.INFO,
) : Integration, Closeable {
  private lateinit var tree: BugTrackTimberTree
  private lateinit var logger: ILogger

  private companion object {
    init {
      BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtracking-android-timber", VERSION_NAME)
    }
  }

  override fun register(scopes: IScopes, options: BugTrackOptions) {
    logger = options.logger

    tree = BugTrackTimberTree(scopes, minEventLevel, minBreadcrumbLevel, minLogsLevel)
    Timber.plant(tree)

    logger.log(BugTrackLevel.DEBUG, "BugTrackTimberIntegration installed.")
    addIntegrationToSdkVersion("Timber")
  }

  override fun close() {
    if (this::tree.isInitialized) {
      Timber.uproot(tree)

      if (this::logger.isInitialized) {
        logger.log(BugTrackLevel.DEBUG, "BugTrackTimberIntegration removed.")
      }
    }
  }
}
