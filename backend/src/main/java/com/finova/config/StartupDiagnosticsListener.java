package com.finova.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationFailedEvent;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Logs non-secret lifecycle milestones so Render port binding and startup health
 * are immediately visible without exposing credentials or configuration secrets.
 */
@Component
public class StartupDiagnosticsListener {

    private static final Logger log = LoggerFactory.getLogger(StartupDiagnosticsListener.class);

    private final Environment environment;

    public StartupDiagnosticsListener(Environment environment) {
        this.environment = environment;
    }

    @EventListener
    public void onWebServerInitialized(WebServerInitializedEvent event) {
        int port = event.getWebServer().getPort();
        String address = environment.getProperty("server.address", "0.0.0.0");
        String profiles = String.join(",", Arrays.asList(environment.getActiveProfiles()));
        log.info("FINOVA HTTP server bound and listening on {}:{} (activeProfiles=[{}])",
                address, port, profiles.isBlank() ? "default" : profiles);
    }

    @EventListener
    public void onApplicationReady(ApplicationReadyEvent event) {
        log.info("FINOVA backend startup completed in {} ms and is ready for health checks at /api/health.",
                event.getTimeTaken().toMillis());
    }

    @EventListener
    public void onApplicationFailed(ApplicationFailedEvent event) {
        Throwable ex = event.getException();
        log.error("FINOVA backend startup failed: {}", ex != null ? ex.getMessage() : "unknown startup error");
    }
}
