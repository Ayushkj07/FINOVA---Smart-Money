package com.finova.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import java.net.URI;

/**
 * In production, all frontend SPA pages live on the Vercel deployment domain.
 * Redirecting browser GET navigations (including Google OAuth callbacks hitting
 * GOOGLE_REDIRECT_URI on Render and any stale /dashboard or /income tabs)
 * ensures users always return to Vercel and never hit a backend 404.
 */
@Controller
@Profile("prod")
public class ProductionFrontendRedirectController {

    private static final String DEFAULT_FRONTEND_URL = "https://finova-smart-money.vercel.app";

    @Value("${app.frontend.url:https://finova-smart-money.vercel.app}")
    private String frontendUrl;

    @GetMapping({
            "/",
            "/login",
            "/register",
            "/forgot-password",
            "/verify-otp",
            "/privacy-policy",
            "/terms",
            "/dashboard",
            "/income",
            "/expenses",
            "/budgets",
            "/savings",
            "/debts",
            "/subscriptions",
            "/ai",
            "/analytics",
            "/advanced",
            "/profile",
            "/admin",
            "/settings/connected-apps",
            "/settings/connected-apps/callback",
            "/auth/google/callback",
            "/google-callback",
            "/callback",
            "/learning-assistant",
            "/learning-hub",
            "/virtual-trading",
            "/financial-health",
            "/goal-planner",
            "/knowledge-assessment",
            "/financial-reports",
            "/investor-awareness",
            "/notifications",
            "/investor-protection/**"
    })
    public ResponseEntity<Void> redirectToVercelFrontend(HttpServletRequest request) {
        String serverName = request.getServerName() != null ? request.getServerName().toLowerCase() : "";
        String targetBase = resolveFrontendBaseUrl();

        // Do not redirect local tests or if host already matches frontend domain
        if (serverName.equals("localhost") || serverName.equals("127.0.0.1") || targetBase.contains(serverName)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        String requestUri = request.getRequestURI() != null ? request.getRequestURI() : "/";
        String query = request.getQueryString();
        String targetUrl = targetBase + requestUri + (query != null && !query.isBlank() ? "?" + query : "");

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(targetUrl))
                .build();
    }

    private String resolveFrontendBaseUrl() {
        String candidate = (frontendUrl != null && !frontendUrl.isBlank() && !frontendUrl.startsWith("${"))
                ? frontendUrl.trim()
                : DEFAULT_FRONTEND_URL;
        return candidate.endsWith("/") ? candidate.substring(0, candidate.length() - 1) : candidate;
    }
}
