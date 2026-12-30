package com.ciplnew.bugtracking.servlet.jakarta;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import jakarta.servlet.ServletContainerInitializer;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletException;
import java.util.Set;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Servlet container initializer used to add the {@link BugTrackServletRequestListener} to the {@link
 * ServletContext}.
 */
@Open
public class BugTrackServletContainerInitializer implements ServletContainerInitializer {

  static {
    BugTrackIntegrationPackageStorage.getInstance()
        .addPackage("maven:io.github.cipl-sheik:bugtrack-servlet-jakarta", BuildConfig.VERSION_NAME);
  }

  @Override
  public void onStartup(@Nullable Set<Class<?>> c, @NotNull ServletContext ctx)
      throws ServletException {
    ctx.addListener(BugTrackServletRequestListener.class);
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("Servlet-Jakarta");
  }
}
