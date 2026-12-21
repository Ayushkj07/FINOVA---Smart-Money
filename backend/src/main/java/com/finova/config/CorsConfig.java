package com.finova.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Configuration
public class CorsConfig {

    private static final Logger log = LoggerFactory.getLogger(CorsConfig.class);

    @Value("${app.cors.allowed-origins:https://finova-smart-money.vercel.app,http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173,http://localhost:8080}")
    private String allowedOrigins;

    private final Environment environment;

    public CorsConfig(Environment environment) {
        this.environment = environment;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        boolean isProd = environment.acceptsProfiles(Profiles.of("prod"));

        List<String> cleanOrigins = new ArrayList<>();
        for (String raw : allowedOrigins.split(",")) {
            String candidate = raw.trim();
            if (candidate.isEmpty()) continue;
            if ("*".equals(candidate) || candidate.contains("*")) {
                log.warn("Rejected wildcard CORS origin entry '{}' for security compliance.", candidate);
                continue;
            }
            if (isProd && (candidate.startsWith("http://localhost") || candidate.startsWith("http://127.0.0.1"))) {
                // Skip localhost dev defaults automatically in production unless explicitly desired cleanly; keep approved https origins
                continue;
            }
            cleanOrigins.add(candidate);
        }

        if (isProd && cleanOrigins.isEmpty()) {
            cleanOrigins.add("https://finova-smart-money.vercel.app");
        }

        configuration.setAllowedOrigins(cleanOrigins);

        // Allow local dynamic dev ports ONLY in non-production environments (h2 / dev / test)
        if (!isProd) {
            configuration.addAllowedOriginPattern("http://localhost:[*]");
            configuration.addAllowedOriginPattern("http://127.0.0.1:[*]");
        }

        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList(
                "Authorization", "Content-Type", "Accept", "X-Requested-With",
                "Origin", "Access-Control-Request-Method", "Access-Control-Request-Headers"));
        configuration.setExposedHeaders(Arrays.asList("Authorization", "Content-Disposition"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
