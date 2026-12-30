package com.ciplnew.bugtracking.spring.boot;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.boot.SpringBootVersion;
import org.springframework.boot.context.event.ApplicationContextInitializedEvent;
import org.springframework.context.ApplicationListener;

final class BugTrackSpringVersionChecker
    implements ApplicationListener<ApplicationContextInitializedEvent> {

  private static final Log logger = LogFactory.getLog(BugTrackSpringVersionChecker.class);

  @Override
  public void onApplicationEvent(ApplicationContextInitializedEvent event) {

    String springBootVersion = SpringBootVersion.getVersion();
    if (springBootVersion != null && !springBootVersion.startsWith("2")) {
      logger.warn("############################### WARNING ###############################");
      logger.warn("##                                                                   ##");
      logger.warn("##            !Incompatible Spring Boot Version detected!            ##");
      logger.warn("##              Please see the bugtracking docs linked below              ##");
      logger.warn("##                Choose your Spring Boot version and                ##");
      logger.warn("##                  install the matching dependency                  ##");
      logger.warn("##                                                                   ##");
      logger.warn("## https://docs.bugtracking.io/platforms/java/guides/spring-boot/#install ##");
      logger.warn("##                                                                   ##");
      logger.warn("#######################################################################");
    }
  }
}
