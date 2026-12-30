package com.ciplnew.bugtracking;

public interface ISocketTagger {
  /** Tags the sockets traffic originating from the BugTrack HttpConnection thread. */
  void tagSockets();

  /** Untags the sockets traffic originating from the BugTrack HttpConnection thread. */
  void untagSockets();
}
