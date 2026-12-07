package com.autohive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AutohiveApplication {

    public static void main(String[] args) {
        SpringApplication.run(AutohiveApplication.class, args);
    }
}
