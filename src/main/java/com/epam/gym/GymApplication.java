package com.epam.gym;

import com.epam.gym.config.AppConfig;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.logging.Logger;

public class GymApplication {
    private static final Logger LOG = Logger.getLogger(GymApplication.class.getName());

    public static void main(String[] args) {
        LOG.info("Starting Gym CRM");
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            LOG.info("Gym CRM initialized");
        } catch (RuntimeException exception) {
            LOG.severe("Gym CRM startup failed");
            throw exception;
        }
        LOG.info("Gym CRM context closed");
    }
}
