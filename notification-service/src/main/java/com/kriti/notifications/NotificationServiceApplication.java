package com.kriti.notifications;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class NotificationServiceApplication {
    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        System.out.println("ENV MAIL_USERNAME = [" + System.getenv("MAIL_USERNAME") + "]");
        SpringApplication.run(NotificationServiceApplication.class, args);
    }
}
