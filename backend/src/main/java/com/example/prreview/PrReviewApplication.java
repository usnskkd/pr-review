package com.example.prreview;

import com.example.prreview.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class PrReviewApplication {

    public static void main(String[] args) {
        SpringApplication.run(PrReviewApplication.class, args);
    }
}
