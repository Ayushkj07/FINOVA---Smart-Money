package com.finova.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;

/**
 * Normalizes cloud provider database URLs (e.g., Render, Railway, AWS, PlanetScale).
 * On Render cloud (or when prod/mysql profile is active), enforces MySQL driver and MySQLDialect
 * and neutralizes accidental H2 settings, while keeping local 'h2' development working seamlessly.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        boolean onRender = Boolean.parseBoolean(environment.getProperty("RENDER")) ||
                environment.getProperty("RENDER_SERVICE_ID") != null;

        String activeProfile = environment.getProperty("spring.profiles.active");
        if (activeProfile == null || activeProfile.isBlank()) {
            activeProfile = environment.getProperty("SPRING_PROFILES_ACTIVE");
        }

        // Preserve explicit local H2 development when NOT running on Render cloud
        if (!onRender && "h2".equalsIgnoreCase(activeProfile)) {
            return;
        }

        String rawUrl = environment.getProperty("spring.datasource.url");
        if (rawUrl == null || rawUrl.isBlank()) {
            rawUrl = environment.getProperty("SPRING_DATASOURCE_URL");
        }
        if (rawUrl == null || rawUrl.isBlank()) {
            rawUrl = environment.getProperty("DATABASE_URL");
        }

        Map<String, Object> normalizedProps = new HashMap<>();

        if (onRender) {
            normalizedProps.put("spring.profiles.active", "prod");
            normalizedProps.put("spring.h2.console.enabled", "false");
            environment.addActiveProfile("prod");
        }

        if (rawUrl != null && !rawUrl.isBlank()) {
            String trimmedUrl = rawUrl.trim();

            try {
                if (trimmedUrl.startsWith("mysql://") || trimmedUrl.startsWith("mysqls://")) {
                    URI uri = new URI(trimmedUrl.replace("mysqls://", "mysql://"));
                    String host = uri.getHost();
                    int port = uri.getPort() == -1 ? 3306 : uri.getPort();
                    String path = uri.getPath() != null && !uri.getPath().isBlank() ? uri.getPath() : "/finova_db";
                    String query = uri.getQuery();

                    StringBuilder jdbcUrl = new StringBuilder("jdbc:mysql://")
                            .append(host)
                            .append(":")
                            .append(port)
                            .append(path);

                    if (query != null && !query.isBlank()) {
                        jdbcUrl.append("?").append(query);
                    } else {
                        jdbcUrl.append("?useSSL=true&serverTimezone=UTC&allowPublicKeyRetrieval=true");
                    }

                    trimmedUrl = jdbcUrl.toString();
                    normalizedProps.put("spring.datasource.url", trimmedUrl);

                    if (uri.getUserInfo() != null && !uri.getUserInfo().isBlank()) {
                        String[] userParts = uri.getUserInfo().split(":", 2);
                        if (userParts.length > 0 && !userParts[0].isBlank() &&
                                environment.getProperty("spring.datasource.username") == null) {
                            normalizedProps.put("spring.datasource.username", userParts[0]);
                        }
                        if (userParts.length > 1 && !userParts[1].isBlank() &&
                                environment.getProperty("spring.datasource.password") == null) {
                            normalizedProps.put("spring.datasource.password", userParts[1]);
                        }
                    }
                }

                // If URL is MySQL (or normalized to MySQL), enforce MySQL driver and dialect
                if (trimmedUrl.startsWith("jdbc:mysql:")) {
                    normalizedProps.put("spring.datasource.url", trimmedUrl);
                    normalizedProps.put("spring.datasource.driver-class-name", "com.mysql.cj.jdbc.Driver");
                    normalizedProps.put("spring.jpa.properties.hibernate.dialect", "org.hibernate.dialect.MySQLDialect");
                    normalizedProps.put("spring.flyway.enabled", "true");
                    normalizedProps.put("spring.h2.console.enabled", "false");
                    if (activeProfile == null || activeProfile.isBlank() || "h2".equalsIgnoreCase(activeProfile)) {
                        normalizedProps.put("spring.profiles.active", "prod");
                        environment.addActiveProfile("prod");
                    }
                }
            } catch (Exception ignored) {
                // Handled by Spring DataSource / startup diagnostics
            }
        }

        // Fail clearly in cloud/prod rather than silently dropping to H2/in-memory
        if (onRender && (rawUrl == null || rawUrl.isBlank() || rawUrl.trim().toLowerCase().startsWith("jdbc:h2:"))) {
            throw new IllegalStateException(
                    "Production cloud deployment requires SPRING_DATASOURCE_URL or DATABASE_URL pointing to MySQL. Refusing to fall back to H2/in-memory storage.");
        }

        if (!normalizedProps.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource("finovaNormalizedDataSource", normalizedProps));
        }
    }
}
