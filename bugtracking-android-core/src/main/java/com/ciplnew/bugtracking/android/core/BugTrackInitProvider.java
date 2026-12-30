package com.ciplnew.bugtracking.android.core;

import android.content.Context;
import android.content.pm.ProviderInfo;
import android.net.Uri;
import com.ciplnew.bugtracking.HybridSdkApi;
import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import com.ciplnew.bugtracking.BugTrackLevel;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@HybridSdkApi
@ApiStatus.Internal
public final class BugTrackInitProvider extends EmptySecureContentProvider {

  @Override
  public boolean onCreate() {
    AndroidLogger logger = new AndroidLogger();
    final Context context = getContext();
    if (context == null) {
      logger.log(BugTrackLevel.FATAL, "App. Context from ContentProvider is null");
      return false;
    }

    if (ManifestMetadataReader.isAutoInit(context, logger)
        && !ContextUtils.appIsLibraryForComposePreview(context)) {
      BugTrackAndroid.init(context, logger);
      BugTrackIntegrationPackageStorage.getInstance().addIntegration("AutoInit");
    }
    return true;
  }

  @Override
  public void shutdown() {
    BugTrack.close();
  }

  @Override
  public void attachInfo(@NotNull Context context, @NotNull ProviderInfo info) {
    // applicationId is expected to be prepended. See AndroidManifest.xml
    if (BugTrackInitProvider.class.getName().equals(info.authority)) {
      throw new IllegalStateException(
          "An applicationId is required to fulfill the manifest placeholder.");
    }
    super.attachInfo(context, info);
  }

  @Override
  public @Nullable String getType(@NotNull Uri uri) {
    return null;
  }
}
