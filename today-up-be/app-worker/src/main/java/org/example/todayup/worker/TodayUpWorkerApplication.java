package org.example.todayup.worker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "org.example.todayup")
public class TodayUpWorkerApplication {

    public static void main(String[] args) {
        SpringApplication.run(TodayUpWorkerApplication.class, args);
    }
}
