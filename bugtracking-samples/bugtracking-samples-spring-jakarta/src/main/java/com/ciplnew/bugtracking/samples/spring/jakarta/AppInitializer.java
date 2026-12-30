package com.ciplnew.bugtracking.samples.spring.jakarta;

import com.ciplnew.bugtracking.spring.jakarta.tracing.BugTrackTracingFilter;
import jakarta.servlet.Filter;
import org.springframework.web.filter.DelegatingFilterProxy;
import org.springframework.web.filter.RequestContextFilter;
import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer;

public class AppInitializer extends AbstractAnnotationConfigDispatcherServletInitializer {

  @Override
  protected String[] getServletMappings() {
    return new String[] {"/*"};
  }

  @Override
  protected Class<?>[] getRootConfigClasses() {
    return new Class<?>[] {AppConfig.class, SecurityConfiguration.class};
  }

  @Override
  protected Class<?>[] getServletConfigClasses() {
    return new Class<?>[] {WebConfig.class};
  }

  @Override
  protected Filter[] getServletFilters() {
    // creates BugTrack transactions around incoming HTTP requests
    BugTrackTracingFilter bugtrackingTracingFilter = new BugTrackTracingFilter();

    // filter required by Spring Security
    DelegatingFilterProxy springSecurityFilterChain = new DelegatingFilterProxy();
    springSecurityFilterChain.setTargetBeanName("springSecurityFilterChain");
    // sets request on RequestContextHolder
    RequestContextFilter requestContextFilter = new RequestContextFilter();

    // sets BugTrack user on the scope
    DelegatingFilterProxy bugtrackingUserFilterProxy = new DelegatingFilterProxy();
    bugtrackingUserFilterProxy.setTargetBeanName("bugtrackingUserFilter");

    return new Filter[] {
      bugtrackingTracingFilter, springSecurityFilterChain, requestContextFilter, bugtrackingUserFilterProxy
    };
  }
}
