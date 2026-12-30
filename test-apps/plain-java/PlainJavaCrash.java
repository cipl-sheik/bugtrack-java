import com.ciplnew.bugtracking.BugTrack;

public final class PlainJavaCrash {
  public static void main(String[] args) {
    BugTrack.init();
    throw new IllegalStateException("plain-java-uncaught-exception-group");
  }
}
