package com.smartlocalservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SmartLocalServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartLocalServiceApplication.class, args);
    }
}
