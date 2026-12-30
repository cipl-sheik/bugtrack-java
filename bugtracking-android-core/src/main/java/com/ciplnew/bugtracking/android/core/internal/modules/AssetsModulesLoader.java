package com.ciplnew.bugtracking.android.core.internal.modules;

import android.content.Context;
import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.IBugTrackExecutorService;
import com.ciplnew.bugtracking.BugTrackLevel;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.android.core.ContextUtils;
import com.ciplnew.bugtracking.internal.LegacyOptionsBridge;
import com.ciplnew.bugtracking.internal.modules.ModulesLoader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.TreeMap;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class AssetsModulesLoader extends ModulesLoader {

  private final @NotNull Context context;

  /**
   * @deprecated reads the executor from the deprecated {@link BugTrackOptions#getExecutorService()};
   *     it will be removed in 9.0.
   */
  @Deprecated
  public AssetsModulesLoader(final @NotNull Context context, final @NotNull BugTrackOptions options) {
    this(context, options.getLogger(), LegacyOptionsBridge.executorOf(options));
  }

  @SuppressWarnings("FutureReturnValueIgnored")
  public AssetsModulesLoader(
      final @NotNull Context context,
      final @NotNull ILogger logger,
      final @NotNull IBugTrackExecutorService executorService) {
    super(logger);
    this.context = ContextUtils.getApplicationContext(context);

    // pre-load modules on a bg thread to avoid doing so on the main thread in case of a crash/error
    try {
      executorService.submit(() -> {
        getOrLoadModules();
      });
    } catch (Throwable e) {
      logger.log(BugTrackLevel.ERROR, "AssetsModulesLoader submit failed", e);
    }
  }

  @Override
  protected Map<String, String> loadModules() {
    final Map<String, String> modules = new TreeMap<>();

    try (final InputStream stream = context.getAssets().open(EXTERNAL_MODULES_FILENAME)) {
      return parseStream(stream);
    } catch (FileNotFoundException e) {
      logger.log(BugTrackLevel.INFO, "%s file was not found.", EXTERNAL_MODULES_FILENAME);
    } catch (IOException e) {
      logger.log(BugTrackLevel.ERROR, "Error extracting modules.", e);
    }
    return modules;
  }
}
