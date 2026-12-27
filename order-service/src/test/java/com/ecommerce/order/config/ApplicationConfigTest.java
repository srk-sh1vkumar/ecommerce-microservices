package com.ecommerce.order.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationConfigTest {

    @Test
    @DisplayName("application.yml can be loaded and keeps its database and mail settings")
    void applicationYamlLoads() throws Exception {
        List<PropertySource<?>> documents = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"));

        PropertySource<?> defaults = documents.get(0);
        assertThat(defaults.getProperty("spring.application.name")).hasToString("order-service");
        assertThat(defaults.getProperty("spring.data.mongodb.uri")).isNotNull();
        assertThat(defaults.getProperty("spring.cache.type")).hasToString("redis");
        assertThat(defaults.getProperty("spring.mail.host")).isNotNull();
        // Without this, the service reports DOWN whenever mail is not set up
        assertThat(defaults.getProperty("management.health.mail.enabled")).hasToString("${MAIL_ENABLED:false}");
    }
}
