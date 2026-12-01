package com.organization.sso;

import com.organization.sso.config.SsoProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableConfigurationProperties(SsoProperties.class)
@EnableScheduling
public class SsoIdentityApplication {

    public static void main(String[] args) {
        SpringApplication.run(SsoIdentityApplication.class, args);
    }
}
