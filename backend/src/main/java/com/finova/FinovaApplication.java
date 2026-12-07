package com.finova;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.List;

@SpringBootApplication
@EnableScheduling
@EnableAsync
public class FinovaApplication {

    private static final Logger log = LoggerFactory.getLogger(FinovaApplication.class);

    public static void main(String[] args) {
        // Prevent SecureRandom entropy blocking in containerized Linux environments
        if (System.getProperty("java.security.egd") == null) {
            System.setProperty("java.security.egd", "file:/dev/./urandom");
        }
        loadDotEnv();
        configureSslTrustStore();
        enforceProductionProfileOnCloud();
        SpringApplication.run(FinovaApplication.class, args);
    }

    /**
     * Prevents accidental activation of the local 'h2' profile when running in cloud production (e.g. Render).
     */
    private static void enforceProductionProfileOnCloud() {
        String isRender = System.getenv("RENDER");
        String renderServiceId = System.getenv("RENDER_SERVICE_ID");
        boolean onCloud = Boolean.parseBoolean(isRender) || (renderServiceId != null && !renderServiceId.isBlank());

        String currentProfile = System.getProperty("spring.profiles.active");
        if (currentProfile == null || currentProfile.isBlank()) {
            currentProfile = System.getProperty("SPRING_PROFILES_ACTIVE");
        }
        if (currentProfile == null || currentProfile.isBlank()) {
            currentProfile = System.getenv("SPRING_PROFILES_ACTIVE");
        }

        if (onCloud) {
            if (currentProfile == null || "h2".equalsIgnoreCase(currentProfile) || currentProfile.isBlank()) {
                log.warn("Render cloud deployment detected. Overriding active profile from '{}' to 'prod' for production.", currentProfile);
                System.setProperty("spring.profiles.active", "prod");
            }
            String assignedPort = System.getenv("PORT");
            log.info("Render HTTP binding config: server.address=0.0.0.0, PORT={}",
                    (assignedPort != null && !assignedPort.isBlank()) ? assignedPort : "8080 (default)");
            logCloudDatabaseDiagnostic();
        } else if (currentProfile == null || currentProfile.isBlank()) {
            // Default to 'prod' if nothing is configured
            System.setProperty("spring.profiles.active", "prod");
        }
    }

    /**
     * Logs a sanitized summary (host/port/database only, no credentials) of the configured cloud database
     * so connection failures in Render logs immediately show which endpoint was attempted.
     */
    private static void logCloudDatabaseDiagnostic() {
        String rawUrl = System.getProperty("SPRING_DATASOURCE_URL");
        String sourceVar = "SPRING_DATASOURCE_URL";
        if (rawUrl == null || rawUrl.isBlank()) {
            rawUrl = System.getenv("SPRING_DATASOURCE_URL");
        }
        if (rawUrl == null || rawUrl.isBlank()) {
            rawUrl = System.getProperty("DATABASE_URL");
            sourceVar = "DATABASE_URL";
        }
        if (rawUrl == null || rawUrl.isBlank()) {
            rawUrl = System.getenv("DATABASE_URL");
            sourceVar = "DATABASE_URL";
        }

        if (rawUrl == null || rawUrl.isBlank()) {
            log.error("FATAL DATABASE CONFIG ON RENDER: Neither SPRING_DATASOURCE_URL nor DATABASE_URL is set. Configure an external MySQL database URL in Render Environment Variables.");
            return;
        }

        String sanitizedTarget = sanitizeDatabaseTarget(rawUrl.trim());
        log.info("Render database source ({}) target endpoint: {}", sourceVar, sanitizedTarget);

        String lower = sanitizedTarget.toLowerCase();
        if (lower.contains("localhost") || lower.contains("127.0.0.1")) {
            log.error("FATAL DATABASE CONFIG ON RENDER: {} points to '{}'. Render Web Services do NOT run MySQL on localhost inside the container. Set SPRING_DATASOURCE_URL to an external managed MySQL host (e.g., Aiven, TiDB Cloud, Railway, AWS RDS).", sourceVar, sanitizedTarget);
        }
    }

    private static String sanitizeDatabaseTarget(String url) {
        try {
            String forUri = url.startsWith("jdbc:") ? url.substring(5) : url;
            URI uri = URI.create(forUri);
            if (uri.getHost() != null) {
                int port = uri.getPort();
                String portPart = port > 0 ? ":" + port : "";
                String pathPart = uri.getPath() != null ? uri.getPath() : "";
                return uri.getScheme() + "://" + uri.getHost() + portPart + pathPart;
            }
        } catch (Exception ignored) {
            // Fallback: strip userinfo and query parameters manually
        }
        String withoutQuery = url.split("\\?", 2)[0];
        return withoutQuery.replaceAll("://[^@/]+@", "://***@");
    }

    private static void configureSslTrustStore() {
        // If a custom truststore is already specified explicitly via CLI or environment, respect it
        if (System.getProperty("javax.net.ssl.trustStore") != null ||
            System.getProperty("javax.net.ssl.trustStoreType") != null) {
            log.info("Custom SSL truststore already defined via system properties: {}",
                    System.getProperty("javax.net.ssl.trustStore", System.getProperty("javax.net.ssl.trustStoreType")));
            return;
        }

        // Check if dedicated application truststore exists on filesystem
        List<File> candidates = List.of(
                new File("finova-truststore.jks"),
                new File("backend/finova-truststore.jks"),
                new File("../finova-truststore.jks"),
                new File("backend/src/main/resources/certs/finova-truststore.jks"),
                new File("src/main/resources/certs/finova-truststore.jks")
        );

        for (File f : candidates) {
            if (f.exists() && f.isFile()) {
                System.setProperty("javax.net.ssl.trustStore", f.getAbsolutePath());
                System.setProperty("javax.net.ssl.trustStorePassword", "changeit");
                log.info("Configured dedicated Java SSL truststore: {}", f.getAbsolutePath());
                return;
            }
        }

        // On Windows environments with antivirus SSL scanning (such as Norton Web/Mail Shield),
        // fallback to Windows native Root CA store so all OS-trusted security software CAs are validated.
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            try {
                KeyStore winStore = KeyStore.getInstance("WINDOWS-ROOT");
                winStore.load(null, null);
                if (winStore.size() > 0) {
                    System.setProperty("javax.net.ssl.trustStoreType", "WINDOWS-ROOT");
                    log.info("Configured Java SSL truststore to WINDOWS-ROOT ({} root certificates active).", winStore.size());
                    return;
                }
            } catch (Exception e) {
                log.warn("Could not initialize WINDOWS-ROOT truststore: {}", e.getMessage());
            }
        }
    }

    private static void loadDotEnv() {
        // Skip .env file loading in Render production cloud environment to prevent local config leakage
        String isRender = System.getenv("RENDER");
        String renderServiceId = System.getenv("RENDER_SERVICE_ID");
        if (Boolean.parseBoolean(isRender) || (renderServiceId != null && !renderServiceId.isBlank())) {
            log.info("Render production cloud environment detected. Skipping local .env file parsing.");
            return;
        }

        List<File> candidates = List.of(
                new File(".env"),
                new File("../.env"),
                new File(System.getProperty("user.dir"), ".env")
        );

        File envFile = null;
        for (File candidate : candidates) {
            if (candidate.exists() && candidate.isFile()) {
                envFile = candidate;
                break;
            }
        }

        if (envFile == null) {
            log.info("No .env file found in candidate locations. Proceeding with standard system environment.");
            return;
        }

        log.info("Loading environment configuration from: {}", envFile.getAbsolutePath());
        int loadedCount = 0;
        try (BufferedReader reader = new BufferedReader(new FileReader(envFile, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int eqIdx = line.indexOf('=');
                if (eqIdx > 0) {
                    String key = line.substring(0, eqIdx).trim();
                    String value = line.substring(eqIdx + 1).trim();

                    // Strip matching outer quotes
                    if ((value.startsWith("\"") && value.endsWith("\"")) ||
                        (value.startsWith("'") && value.endsWith("'"))) {
                        if (value.length() >= 2) {
                            value = value.substring(1, value.length() - 1).trim();
                        }
                    }

                    // Never overwrite already-defined OS environment variables or Java system properties
                    if (!value.isEmpty() && System.getProperty(key) == null && System.getenv(key) == null) {
                        System.setProperty(key, value);
                        loadedCount++;
                    }
                }
            }
            log.info("Loaded {} environment variables from .env successfully into application properties.", loadedCount);
        } catch (Exception e) {
            log.warn("Failed to read .env file ({}): {}", envFile.getAbsolutePath(), e.getMessage());
        }
    }
}
