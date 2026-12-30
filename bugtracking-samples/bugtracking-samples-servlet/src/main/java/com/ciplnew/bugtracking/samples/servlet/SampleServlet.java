package com.ciplnew.bugtracking.samples.servlet;

import com.ciplnew.bugtracking.BugTrack;
import com.ciplnew.bugtracking.BugTrackLevel;
import java.io.IOException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public final class SampleServlet extends HttpServlet {
  static final long serialVersionUID = 1L;

  @Override
  protected void doGet(HttpServletRequest req, HttpServletResponse resp)
      throws ServletException, IOException {
    // every event sent to bugtracking gets decorated with HTTP request data like headers, request
    // parameters, url
    BugTrack.captureMessage("Some warning!", BugTrackLevel.WARNING);

    resp.getWriter().println("Hello World");
  }
}
