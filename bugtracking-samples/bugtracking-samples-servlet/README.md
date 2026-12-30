# BugTrack Sample Servlet

Sample application showing how to use BugTrack with a non-Spring Java servlet application.

## How to build?

From the module directory execute a command:

```
../../gradlew build
```

## How to run?

To see events triggered in this sample application in your BugTrack dashboard, go to `src/main/java/com/ciplnew/bugtracking/samples/servlet/BugTrackInitializer.java` and replace the test DSN with your own DSN. 

Deploy `build/libs/bugtracking-samples-servlet-0.0.1-SNAPSHOT.war` to the servlet container or application server of your choice.
