package com.finova;

import com.finova.entity.OAuthAccount;
import com.finova.entity.User;
import com.finova.exception.BadRequestException;
import com.finova.integration.google.config.TokenEncryptionService;
import com.finova.integration.google.controller.GoogleIntegrationController;
import com.finova.integration.google.dto.GoogleCallbackRequest;
import com.finova.integration.google.dto.GoogleConnectResponse;
import com.finova.integration.google.entity.GoogleAccount;
import com.finova.integration.google.entity.GoogleIntegration;
import com.finova.integration.google.entity.GoogleOAuthToken;
import com.finova.integration.google.entity.GoogleSyncLog;
import com.finova.integration.google.repository.GoogleAccountRepository;
import com.finova.integration.google.repository.GoogleIntegrationRepository;
import com.finova.integration.google.repository.GoogleOAuthTokenRepository;
import com.finova.integration.google.repository.GoogleSyncLogRepository;
import com.finova.integration.google.service.*;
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
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

public class GoogleOAuthCallbackTest {

    private static final String PROD_REDIRECT_URI = "https://finova-backend-dno8.onrender.com/settings/connected-apps/callback";

    private GoogleAccountRepository googleAccountRepository;
    private GoogleIntegrationRepository googleIntegrationRepository;
    private GoogleOAuthTokenRepository googleOAuthTokenRepository;
    private GoogleSyncLogRepository googleSyncLogRepository;
    private OAuthAccountRepository oauthAccountRepository;
    private UserRepository userRepository;
    private TokenEncryptionService tokenEncryptionService;
    private GoogleOAuthServiceImpl googleOAuthService;
    private GoogleIntegrationController controller;
    private MockRestServiceServer mockServer;

    private User user1;
    private User user2;

    @BeforeEach
    void setUp() {
        googleAccountRepository = mock(GoogleAccountRepository.class);
        googleIntegrationRepository = mock(GoogleIntegrationRepository.class);
        googleOAuthTokenRepository = mock(GoogleOAuthTokenRepository.class);
        googleSyncLogRepository = mock(GoogleSyncLogRepository.class);
        oauthAccountRepository = mock(OAuthAccountRepository.class);
        userRepository = mock(UserRepository.class);
        tokenEncryptionService = new TokenEncryptionService("test-encryption-key-for-unit-tests");

        googleOAuthService = new GoogleOAuthServiceImpl(
                googleAccountRepository,
                googleIntegrationRepository,
                googleOAuthTokenRepository,
                googleSyncLogRepository,
                oauthAccountRepository,
                userRepository,
                mock(RoleRepository.class),
                mock(UserProfileRepository.class),
                tokenEncryptionService,
                mock(OtpChallengeService.class),
                mock(RefreshTokenRepository.class),
                new JwtTokenProvider()
        );

        RestTemplate restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.createServer(restTemplate);
        ReflectionTestUtils.setField(googleOAuthService, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(googleOAuthService, "clientId", "test-client-id.apps.googleusercontent.com");
        ReflectionTestUtils.setField(googleOAuthService, "clientSecret", "test-client-secret-value");
        ReflectionTestUtils.setField(googleOAuthService, "redirectUri", PROD_REDIRECT_URI);

        controller = new GoogleIntegrationController(
                googleOAuthService,
                mock(GoogleCalendarService.class),
                mock(GoogleSheetsService.class),
                mock(GoogleDriveService.class),
                mock(GoogleGmailService.class),
                googleSyncLogRepository
        );

        user1 = new User();
        user1.setId(42L);
        user1.setEmail("student@finova.edu");
        user1.setFullName("Student Tester");

        user2 = new User();
        user2.setId(99L);
        user2.setEmail("other@finova.edu");
        user2.setFullName("Other User");

        when(userRepository.findById(42L)).thenReturn(Optional.of(user1));
        when(userRepository.findById(99L)).thenReturn(Optional.of(user2));
    }

    @Test
    @DisplayName("Successful Connected Apps OAuth callback exchanges code, validates single-use state, encrypts tokens, and links user")
    void testSuccessfulConnectedAppsCallback() {
        GoogleConnectResponse authRes = googleOAuthService.getAuthorizationUrl(42L, "CALENDAR", PROD_REDIRECT_URI);

        mockServer.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("code=google-auth-code-xyz")))
                .andRespond(withSuccess(
                        "{\"access_token\":\"plain-access-token-123\",\"refresh_token\":\"plain-refresh-token-456\",\"expires_in\":3600,\"scope\":\"openid email profile https://www.googleapis.com/auth/calendar.events\"}",
                        MediaType.APPLICATION_JSON
                ));

        mockServer.expect(requestTo("https://www.googleapis.com/oauth2/v3/userinfo"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"sub\":\"google-sub-42\",\"email\":\"student@gmail.com\",\"picture\":\"https://lh3.googleusercontent.com/a/pic\",\"email_verified\":true}",
                        MediaType.APPLICATION_JSON
                ));

        when(googleAccountRepository.findByGoogleUserId("google-sub-42")).thenReturn(Optional.empty());
        when(oauthAccountRepository.findByProviderAndProviderUserId("GOOGLE", "google-sub-42")).thenReturn(Optional.empty());
        when(googleAccountRepository.findByUser(user1)).thenReturn(Optional.empty());
        when(oauthAccountRepository.findByUserAndProvider(user1, "GOOGLE")).thenReturn(Optional.empty());
        when(googleOAuthTokenRepository.findByUser(user1)).thenReturn(Optional.empty());
        when(googleIntegrationRepository.findByUserAndServiceName(any(User.class), any(String.class))).thenReturn(Optional.empty());

        googleOAuthService.handleCallback(42L, "google-auth-code-xyz", authRes.getState(), "CALENDAR", PROD_REDIRECT_URI);

        mockServer.verify();

        ArgumentCaptor<GoogleOAuthToken> tokenCaptor = ArgumentCaptor.forClass(GoogleOAuthToken.class);
        verify(googleOAuthTokenRepository).save(tokenCaptor.capture());
        GoogleOAuthToken savedToken = tokenCaptor.getValue();
        assertNotEquals("plain-access-token-123", savedToken.getEncryptedAccessToken());
        assertNotEquals("plain-refresh-token-456", savedToken.getEncryptedRefreshToken());
        assertEquals("plain-access-token-123", tokenEncryptionService.decrypt(savedToken.getEncryptedAccessToken()));
        assertEquals("plain-refresh-token-456", tokenEncryptionService.decrypt(savedToken.getEncryptedRefreshToken()));

        ArgumentCaptor<GoogleIntegration> integrationCaptor = ArgumentCaptor.forClass(GoogleIntegration.class);
        verify(googleIntegrationRepository, atLeast(2)).save(integrationCaptor.capture());
        List<String> connectedServices = integrationCaptor.getAllValues().stream()
                .map(GoogleIntegration::getServiceName)
                .toList();
        assertTrue(connectedServices.contains("CALENDAR"));
        assertTrue(connectedServices.contains("AUTH"));

        verify(googleAccountRepository).save(any(GoogleAccount.class));
        verify(oauthAccountRepository).save(any(OAuthAccount.class));
        verify(googleSyncLogRepository).save(any(GoogleSyncLog.class));

        // State must be single-use: replaying the same state must fail
        assertThrows(BadRequestException.class, () ->
                googleOAuthService.handleCallback(42L, "google-auth-code-xyz", authRes.getState(), "CALENDAR", PROD_REDIRECT_URI)
        );
    }

    @Test
    @DisplayName("Missing, invalid, or cross-user OAuth state is rejected without calling Google")
    void testInvalidOrMismatchedOAuthStateRejected() {
        assertThrows(BadRequestException.class, () ->
                googleOAuthService.handleCallback(42L, "code-1", null, "CALENDAR", PROD_REDIRECT_URI)
        );

        assertThrows(BadRequestException.class, () ->
                googleOAuthService.handleCallback(42L, "code-1", "forged-state_42_CALENDAR", "CALENDAR", PROD_REDIRECT_URI)
        );

        GoogleConnectResponse authForUser1 = googleOAuthService.getAuthorizationUrl(42L, "DRIVE", PROD_REDIRECT_URI);
        BadRequestException mismatchEx = assertThrows(BadRequestException.class, () ->
                googleOAuthService.handleCallback(99L, "code-1", authForUser1.getState(), "DRIVE", PROD_REDIRECT_URI)
        );
        assertTrue(mismatchEx.getMessage().contains("does not match"));
        mockServer.verify();
    }

    @Test
    @DisplayName("Google invalid_grant response produces readable error without exposing client_secret or auth code")
    void testGoogleTokenExchangeErrorSanitized() {
        GoogleConnectResponse authRes = googleOAuthService.getAuthorizationUrl(42L, "SHEETS", PROD_REDIRECT_URI);

        mockServer.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withBadRequest()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_grant\",\"error_description\":\"Malformed auth code.\"}"));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                googleOAuthService.handleCallback(42L, "secret-one-time-code", authRes.getState(), "SHEETS", PROD_REDIRECT_URI)
        );

        assertTrue(ex.getMessage().contains("expired or was already used"));
        assertFalse(ex.getMessage().contains("test-client-secret-value"));
        assertFalse(ex.getMessage().contains("secret-one-time-code"));
        mockServer.verify();
    }

    @Test
    @DisplayName("Expired or missing user session returns 401 and denied Google permissions return readable BadRequestException")
    void testControllerHandlesExpiredSessionAndDeniedPermissions() {
        GoogleCallbackRequest request = new GoogleCallbackRequest("code-1", "state-1", "CALENDAR", null, PROD_REDIRECT_URI);
        ResponseEntity<Map<String, String>> unauthResponse = controller.handleCallback(null, request);
        assertEquals(HttpStatus.UNAUTHORIZED, unauthResponse.getStatusCode());
        assertTrue(unauthResponse.getBody().get("message").contains("session has expired"));

        com.finova.security.UserPrincipal principal = new com.finova.security.UserPrincipal(
                42L, "student@finova.edu", null, "Student Tester", List.of(), true
        );
        GoogleCallbackRequest deniedReq = new GoogleCallbackRequest(null, "state-1", "CALENDAR", "access_denied", PROD_REDIRECT_URI);
        BadRequestException deniedEx = assertThrows(BadRequestException.class, () ->
                controller.handleCallback(principal, deniedReq)
        );
        assertTrue(deniedEx.getMessage().contains("cancelled or permissions were denied"));
    }
}
