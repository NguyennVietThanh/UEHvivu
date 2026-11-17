package vn.uehvivu;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@org.springframework.scheduling.annotation.EnableAsync
public class UehvivuApplication {
  public static void main(String[] args) {
    SpringApplication.run(UehvivuApplication.class, args);
  }
}
