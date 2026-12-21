package com.finova.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

@Configuration
public class WebMvcSpaConfig implements WebMvcConfigurer {

    private final Environment environment;

    public WebMvcSpaConfig(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        boolean isProd = environment.acceptsProfiles(Profiles.of("prod"));

        // Versioned static JS/CSS bundles in assets/ may be cached safely
        registry.addResourceHandler("/assets/**")
                .addResourceLocations("classpath:/static/assets/")
                .setCacheControl(CacheControl.maxAge(30, TimeUnit.DAYS).cachePublic());

        // Never cache index.html so updated Vercel or synced builds are never overridden by stale cached HTML.
        // In production with dedicated Vercel frontend hosting, only allow /settings/connected-apps/callback SPA fallback or static assets cleanly.
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .setCacheControl(CacheControl.noStore())
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        if (resourcePath.startsWith("api/")
                                || resourcePath.startsWith("v3/api-docs")
                                || resourcePath.startsWith("actuator")
                                || resourcePath.startsWith("h2-console")) {
                            return null;
                        }
                        if (isProd && !resourcePath.startsWith("settings/connected-apps/callback")
                                && !resourcePath.startsWith("auth/google/callback")
                                && !resourcePath.equals("google-callback")
                                && !resourcePath.equals("callback")
                                && !resourcePath.endsWith(".svg")
                                && !resourcePath.endsWith(".png")
                                && !resourcePath.endsWith(".ico")) {
                            // Do not serve stale bundled UI on arbitrary backend routes in prod (Vercel hosts the frontend SPA)
                            Resource exact = location.createRelative(resourcePath);
                            return (exact.exists() && exact.isReadable()) ? exact : null;
                        }
                        Resource requestedResource = location.createRelative(resourcePath);
                        return (requestedResource.exists() && requestedResource.isReadable())
                                ? requestedResource
                                : location.createRelative("index.html");
                    }
                });
    }
}
