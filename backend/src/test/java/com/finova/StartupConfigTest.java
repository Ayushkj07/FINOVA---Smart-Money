package com.finova;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class StartupConfigTest {

    private ConfigurableEnvironment loadProdEnvironment(Map<String, Object> envVars) throws Exception {
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        List<PropertySource<?>> baseSources = loader.load("application", new ClassPathResource("application.yml"));
        List<PropertySource<?>> prodSources = loader.load("application-prod", new ClassPathResource("application-prod.yml"));

        ConfigurableEnvironment env = new MockEnvironment();
        if (!envVars.isEmpty()) {
            env.getPropertySources().addFirst(new MapPropertySource("renderEnv", envVars));
        }
        for (PropertySource<?> ps : prodSources) {
            env.getPropertySources().addLast(ps);
        }
        for (PropertySource<?> ps : baseSources) {
            env.getPropertySources().addLast(ps);
        }
        ConfigurationPropertySources.attach(env);
        return env;
    }

    @Test
    @DisplayName("Server binds to 0.0.0.0 and honors Render PORT environment variable")
    void testServerBindsToZeroZeroZeroZeroAndRenderPort() throws Exception {
        ConfigurableEnvironment withRenderPort = loadProdEnvironment(Map.of("PORT", "10000"));
        assertEquals("0.0.0.0", withRenderPort.getProperty("server.address"));
        assertEquals("10000", withRenderPort.getProperty("server.port"));

        ConfigurableEnvironment defaultPort = loadProdEnvironment(Map.of());
        assertEquals("0.0.0.0", defaultPort.getProperty("server.address"));
        assertEquals("8080", defaultPort.getProperty("server.port"));
    }

    @Test
    @DisplayName("Production profile configures bounded MySQL/Hikari timeouts and skips slow WAN ddl-auto update")
    void testProdProfileTimeoutsAndFlywayOwnership() throws Exception {
        ConfigurableEnvironment env = loadProdEnvironment(Map.of());

        assertEquals("none", env.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertEquals("false", env.getProperty("spring.jpa.properties.hibernate.temp.use_jdbc_metadata_defaults"));
        assertEquals("org.hibernate.dialect.MySQLDialect", env.getProperty("spring.jpa.properties.hibernate.dialect"));

        assertEquals("true", env.getProperty("spring.flyway.enabled"));
        assertEquals("1", env.getProperty("spring.datasource.hikari.minimum-idle"));
        assertEquals("15000", env.getProperty("spring.datasource.hikari.connection-timeout"));
        assertEquals("20000", env.getProperty("spring.datasource.hikari.initialization-fail-timeout"));

        assertEquals("10000", env.getProperty("spring.datasource.hikari.data-source-properties.connectTimeout"));
        assertEquals("30000", env.getProperty("spring.datasource.hikari.data-source-properties.socketTimeout"));
        assertEquals("true", env.getProperty("spring.datasource.hikari.data-source-properties.tcpKeepAlive"));
        assertEquals("true", env.getProperty("spring.datasource.hikari.data-source-properties.nullCatalogMeansCurrent"));
        assertEquals("lock_wait_timeout=15", env.getProperty("spring.datasource.hikari.data-source-properties.sessionVariables"));
    }
}
