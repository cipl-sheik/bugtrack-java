# BugTrack Sample Spring 6.0+

Sample application showing how to use BugTrack with [Spring](http://spring.io/) from version `6.0` onwards.

## How to run? 

To see events triggered in this sample application in your BugTrack dashboard, go to `src/main/java/com/ciplnew/bugtracking/samples/spring/jakarta/BugTrackConfig.java` and replace the test DSN with your own DSN. 

Then, execute a command from the module directory:

```
../../gradlew appRun
```

Make an HTTP request that will trigger events:

```
curl -XPOST --user user:password http://localhost:8080/bugtracking-samples-spring-jakarta/person/ -H "Content-Type:application/json" -d '{"firstName":"John","lastName":"Smith"}'
```
