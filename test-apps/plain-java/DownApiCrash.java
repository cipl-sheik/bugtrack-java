import com.ciplnew.bugtracking.BugTrack;

public final class DownApiCrash {
  public static void main(String[] args) {
    BugTrack.init();
    try {
      throw new IllegalStateException("down-api-original-error");
    } catch (IllegalStateException e) {
      BugTrack.captureException(e);
      BugTrack.flush(2000);
      System.out.println("ORIGINAL_ERROR=" + e.getMessage());
      throw e;
    }
  }
}
