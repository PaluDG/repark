package com.repark;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ReParkApplication {
    public static void main(String[] args) { SpringApplication.run(ReParkApplication.class, args); }
}
