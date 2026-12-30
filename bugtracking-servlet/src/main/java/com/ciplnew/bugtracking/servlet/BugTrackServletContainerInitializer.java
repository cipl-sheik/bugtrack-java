package com.ciplnew.bugtracking.servlet;

import com.jakewharton.nopen.annotation.Open;
import com.ciplnew.bugtracking.BugTrackIntegrationPackageStorage;
import java.util.Set;
import javax.servlet.ServletContainerInitializer;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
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
        .addPackage("maven:io.github.cipl-sheik:bugtracking-servlet", BuildConfig.VERSION_NAME);
  }

  @Override
  public void onStartup(@Nullable Set<Class<?>> c, @NotNull ServletContext ctx)
      throws ServletException {
    ctx.addListener(BugTrackServletRequestListener.class);
    BugTrackIntegrationPackageStorage.getInstance().addIntegration("Servlet");
  }
}
