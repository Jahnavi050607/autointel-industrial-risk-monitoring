package com.autointel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.autointel.config.AppProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class AutointelApplication {
    public static void main(String[] args) {
        SpringApplication.run(AutointelApplication.class, args);
    }
}
