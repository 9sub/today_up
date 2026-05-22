package org.example.todayup;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@ConfigurationPropertiesScan(basePackages = "org.example.todayup")
@SpringBootApplication(scanBasePackages = "org.example.todayup")
public class TodayUpApplication {

    public static void main(String[] args) {
        SpringApplication.run(TodayUpApplication.class, args);
    }
}
