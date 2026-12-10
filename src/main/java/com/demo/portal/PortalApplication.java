package com.demo.portal;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class PortalApplication {

    // Fixed demo credentials, documented in the README. Not read from an env var: VM Patcher refuses
    // secret-looking env var names.
    static final String ADMIN_USERNAME = "admin";
    static final String ADMIN_PASSWORD = "demo-admin-2026";

    public static void main(String[] args) {
        SpringApplication.run(PortalApplication.class, args);
    }

    @Bean
    ApplicationRunner seedAdmin(UserStore users) {
        return args -> {
            if (!users.exists(ADMIN_USERNAME)) {
                users.create(ADMIN_USERNAME, ADMIN_PASSWORD, true);
            }
        };
    }
}
