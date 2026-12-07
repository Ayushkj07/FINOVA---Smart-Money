package com.finova;

import com.finova.integration.google.config.TokenEncryptionService;
import com.finova.integration.google.dto.GoogleAuthRequest;
import com.finova.integration.google.dto.GoogleConnectResponse;
import com.finova.integration.google.repository.GoogleAccountRepository;
import com.finova.integration.google.repository.GoogleIntegrationRepository;
import com.finova.integration.google.repository.GoogleOAuthTokenRepository;
import com.finova.integration.google.repository.GoogleSyncLogRepository;
import com.finova.integration.google.service.GoogleOAuthServiceImpl;
import com.finova.repository.OAuthAccountRepository;
import com.finova.repository.RefreshTokenRepository;
import com.finova.repository.RoleRepository;
import com.finova.repository.UserProfileRepository;
import com.finova.repository.UserRepository;
import com.finova.security.JwtTokenProvider;
import com.finova.service.OtpChallengeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

public class GoogleOAuthRedirectUriTest {

    private static final String PROD_REDIRECT_URI = "https://finova-backend-dno8.onrender.com/settings/connected-apps/callback";
    private static final String LOCAL_8080_URI = "http://localhost:8080/settings/connected-apps/callback";
    private static final String LOCAL_5173_URI = "http://localhost:5173/settings/connected-apps/callback";

    private GoogleOAuthServiceImpl googleOAuthService;
    private RestTemplate restTemplate;
    private MockRestServiceServer mockServer;

    @SuppressWarnings("unchecked")
    private static <T> T noopProxy(Class<T> iface) {
        return (T) Proxy.newProxyInstance(
                iface.getClassLoader(),
                new Class<?>[]{iface},
                (proxy, method, args) -> null
        );
    }

    @BeforeEach
    void setUp() {
        googleOAuthService = new GoogleOAuthServiceImpl(
                noopProxy(GoogleAccountRepository.class),
                noopProxy(GoogleIntegrationRepository.class),
                noopProxy(GoogleOAuthTokenRepository.class),
                noopProxy(GoogleSyncLogRepository.class),
                noopProxy(OAuthAccountRepository.class),
                noopProxy(UserRepository.class),
                noopProxy(RoleRepository.class),
                noopProxy(UserProfileRepository.class),
                new TokenEncryptionService("test-encryption-key-for-unit-tests"),
                noopProxy(OtpChallengeService.class),
                noopProxy(RefreshTokenRepository.class),
                new JwtTokenProvider()
        );

        restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.createServer(restTemplate);
        ReflectionTestUtils.setField(googleOAuthService, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(googleOAuthService, "clientId", "test-google-client-id.apps.googleusercontent.com");
        ReflectionTestUtils.setField(googleOAuthService, "clientSecret", "test-google-client-secret");
    }

    @Test
    @DisplayName("Production profile resolves GOOGLE_REDIRECT_URI from environment without localhost fallback")
    void testProdProfileReadsGoogleRedirectUriProperty() throws Exception {
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        List<PropertySource<?>> baseSources = loader.load("application", new ClassPathResource("application.yml"));
        List<PropertySource<?>> prodSources = loader.load("application-prod", new ClassPathResource("application-prod.yml"));

        ConfigurableEnvironment env = new MockEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("renderEnv", Map.of(
                "GOOGLE_REDIRECT_URI", PROD_REDIRECT_URI
        )));
        for (PropertySource<?> ps : prodSources) {
            env.getPropertySources().addLast(ps);
        }
        for (PropertySource<?> ps : baseSources) {
            env.getPropertySources().addLast(ps);
        }
        ConfigurationPropertySources.attach(env);

        assertEquals(PROD_REDIRECT_URI, env.getProperty("app.google.redirect-uri"));
    }

    @Test
    @DisplayName("Production authorization URL enforces GOOGLE_REDIRECT_URI even when customRedirectUri differs")
    void testProductionAuthorizationUrlUsesRegisteredRenderCallback() {
        ReflectionTestUtils.setField(googleOAuthService, "redirectUri", PROD_REDIRECT_URI);

        GoogleConnectResponse withoutCustom = googleOAuthService.getAuthorizationUrl(null, "AUTH", null);
        GoogleConnectResponse withVercelCustom = googleOAuthService.getAuthorizationUrl(
                null, "AUTH", "https://finova-frontend.vercel.app/settings/connected-apps/callback");
        GoogleConnectResponse withLocalCustom = googleOAuthService.getAuthorizationUrl(
                1L, "CALENDAR", LOCAL_5173_URI);

        assertEquals(PROD_REDIRECT_URI, extractRedirectUriParam(withoutCustom.getAuthUrl()));
        assertEquals(PROD_REDIRECT_URI, extractRedirectUriParam(withVercelCustom.getAuthUrl()));
        assertEquals(PROD_REDIRECT_URI, extractRedirectUriParam(withLocalCustom.getAuthUrl()));
    }

    @Test
    @DisplayName("Token exchange uses exact recorded production redirect_uri even if callback sends another origin")
    void testTokenExchangeUsesExactRecordedProductionRedirectUri() {
        ReflectionTestUtils.setField(googleOAuthService, "redirectUri", PROD_REDIRECT_URI);

        GoogleConnectResponse authRes = googleOAuthService.getAuthorizationUrl(
                null, "AUTH", "https://finova-frontend.vercel.app/settings/connected-apps/callback");

        mockServer.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString(
                        "redirect_uri=https%3A%2F%2Ffinova-backend-dno8.onrender.com%2Fsettings%2Fconnected-apps%2Fcallback")))
                .andRespond(withSuccess("{\"access_token\":\"test-access\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));

        // Intentionally fail at userinfo step with empty body after verifying the exact /token redirect_uri
        mockServer.expect(requestTo("https://www.googleapis.com/oauth2/v3/userinfo"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        GoogleAuthRequest callbackReq = new GoogleAuthRequest();
        callbackReq.setCode("auth-code-123");
        callbackReq.setState(authRes.getState());
        callbackReq.setRedirectUri("https://finova-frontend.vercel.app/settings/connected-apps/callback");

        // Userinfo returns {} (no email) after /token assertion; verify /token received the exact production URI
        assertThrows(RuntimeException.class, () -> googleOAuthService.authenticateWithGoogle(callbackReq));
        mockServer.verify();
    }

    @Test
    @DisplayName("Local development preserves both localhost:8080 default and localhost:5173 Vite origin")
    void testLocalDevelopmentRedirectUrisPreserved() {
        ReflectionTestUtils.setField(googleOAuthService, "redirectUri", LOCAL_8080_URI);

        GoogleConnectResponse defaultLocal = googleOAuthService.getAuthorizationUrl(null, "AUTH", null);
        GoogleConnectResponse viteLocal = googleOAuthService.getAuthorizationUrl(null, "AUTH", LOCAL_5173_URI);

        assertEquals(LOCAL_8080_URI, extractRedirectUriParam(defaultLocal.getAuthUrl()));
        assertEquals(LOCAL_5173_URI, extractRedirectUriParam(viteLocal.getAuthUrl()));
    }

    private String extractRedirectUriParam(String authUrl) {
        return UriComponentsBuilder.fromUriString(authUrl)
                .build()
                .getQueryParams()
                .getFirst("redirect_uri");
    }
}
