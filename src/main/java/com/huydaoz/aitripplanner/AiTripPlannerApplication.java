package com.huydaoz.aitripplanner;

import com.huydaoz.aitripplanner.trip.GeminiProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(GeminiProperties.class)
public class AiTripPlannerApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiTripPlannerApplication.class, args);
    }
}
