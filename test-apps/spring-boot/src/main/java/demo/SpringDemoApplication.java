package demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class SpringDemoApplication {
  public static void main(String[] args) {
    SpringApplication.run(SpringDemoApplication.class, args);
  }

  @RestController
  static class DemoController {
    @GetMapping("/boom")
    public String boom() {
      throw new IllegalStateException("spring-controller-exception-group");
    }

    @GetMapping("/forbidden")
    public ResponseEntity<String> forbidden() {
      return ResponseEntity.status(403).body("no-exception");
    }
  }
}
