package com.epam.gym;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.logging.Logger;

@SpringBootApplication
public class GymApplication {
    private static final Logger LOG = Logger.getLogger(GymApplication.class.getName());

    public static void main(String[] args) {
        LOG.info("Starting Gym CRM");
        SpringApplication.run(GymApplication.class, args);
    }
}
