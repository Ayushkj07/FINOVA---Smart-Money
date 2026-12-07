package com.finova;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.entity.User;
import com.finova.exception.BadRequestException;
import com.finova.repository.LoginOtpChallengeRepository;
import com.finova.repository.RefreshTokenRepository;
import com.finova.repository.UserRepository;
import com.finova.security.JwtTokenProvider;
import com.finova.service.impl.EmailServiceImpl;
import com.finova.service.impl.OtpChallengeServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.Collections;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

public class EmailServiceResendTest {

    private static final String RESEND_URL = "https://api.resend.com/emails";
    private static final String TEST_API_KEY = "re_test_secret_key_123456";
    private static final String TEST_FROM = "onboarding@resend.dev";
    private static final String ACCOUNT_EMAIL = "resend-owner@example.com";

    private RestTemplate restTemplate;
    private MockRestServiceServer mockServer;
    private EmailServiceImpl emailService;

    @BeforeEach
    void setUp() throws Exception {
        restTemplate = new RestTemplate();
        mockServer = MockRestServiceServer.createServer(restTemplate);

        ObjectProvider<JavaMailSender> emptyMailProvider = new ObjectProvider<>() {
            @Override
            public JavaMailSender getObject(Object... args) throws BeansException {
                return null;
            }

            @Override
            public JavaMailSender getIfAvailable() throws BeansException {
                return null;
            }

            @Override
            public JavaMailSender getIfUnique() throws BeansException {
                return null;
            }

            @Override
            public JavaMailSender getObject() throws BeansException {
                return null;
            }
        };

        Constructor<EmailServiceImpl> ctor = EmailServiceImpl.class.getDeclaredConstructor(
                ObjectProvider.class, RestTemplate.class, ObjectMapper.class);
        ctor.setAccessible(true);
        emailService = ctor.newInstance(emptyMailProvider, restTemplate, new ObjectMapper());

        ReflectionTestUtils.setField(emailService, "resendApiKey", TEST_API_KEY);
        ReflectionTestUtils.setField(emailService, "resendFromEmail", TEST_FROM);
        ReflectionTestUtils.setField(emailService, "fromEmail", TEST_FROM);
        ReflectionTestUtils.setField(emailService, "fromName", "FINOVA Team");
        ReflectionTestUtils.setField(emailService, "resendApiUrl", RESEND_URL);
        ReflectionTestUtils.setField(emailService, "allowedTestEmail", "");
        ReflectionTestUtils.setField(emailService, "mailHost", "");
    }

    @Test
    @DisplayName("Resend REST API: Successfully sends OTP verification email over HTTPS")
    void testSendVerificationOtpEmailSuccess() {
        assertTrue(emailService.isEmailConfigured());

        mockServer.expect(requestTo(RESEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TEST_API_KEY))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.from").value("FINOVA Team <onboarding@resend.dev>"))
                .andExpect(jsonPath("$.to[0]").value(ACCOUNT_EMAIL))
                .andExpect(jsonPath("$.subject").value("FINOVA – Your Email Verification Code"))
                .andExpect(jsonPath("$.html").value(containsString("654321")))
                .andExpect(jsonPath("$.html").value(containsString("5 minutes")))
                .andExpect(jsonPath("$.text").value(containsString("654321")))
                .andRespond(withSuccess("{\"id\":\"re_email_987654321\"}", MediaType.APPLICATION_JSON));

        assertDoesNotThrow(() ->
                emailService.sendVerificationOtpEmail(ACCOUNT_EMAIL, "Ayush", "654321", 5));

        mockServer.verify();
    }

    @Test
    @DisplayName("Resend REST API: Fails loudly on 403 unverified domain / test-recipient restriction")
    void testSendVerificationOtpEmailFailsOnResend403() {
        String resend403Body = "{\"statusCode\":403,\"name\":\"validation_error\","
                + "\"message\":\"You can only send testing emails to your own email address.\"}";

        mockServer.expect(requestTo(RESEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(resend403Body));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                emailService.sendVerificationOtpEmail("someone-else@example.com", "Alex", "123456", 5));

        assertTrue(ex.getMessage().contains("403"));
        assertTrue(ex.getMessage().contains("You can only send testing emails to your own email address"));
        assertFalse(ex.getMessage().contains(TEST_API_KEY));
        mockServer.verify();
    }

    @Test
    @DisplayName("Resend REST API: Fails on 401 unauthorized without leaking API key")
    void testSendVerificationOtpEmailFailsOnResend401() {
        String resend401Body = "{\"statusCode\":401,\"name\":\"validation_error\",\"message\":\"API key is invalid\"}";

        mockServer.expect(requestTo(RESEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(resend401Body));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                emailService.sendVerificationOtpEmail(ACCOUNT_EMAIL, "Ayush", "123456", 5));

        assertTrue(ex.getMessage().contains("401"));
        assertTrue(ex.getMessage().contains("API key is invalid"));
        assertFalse(ex.getMessage().contains(TEST_API_KEY));
        mockServer.verify();
    }

    @Test
    @DisplayName("Resend REST API: Fails on 500 server error")
    void testSendVerificationOtpEmailFailsOnResend500() {
        mockServer.expect(requestTo(RESEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError().body("{\"message\":\"Internal Resend error\"}"));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                emailService.sendVerificationOtpEmail(ACCOUNT_EMAIL, "Ayush", "123456", 5));

        assertTrue(ex.getMessage().contains("500"));
        mockServer.verify();
    }

    @Test
    @DisplayName("Resend REST API: Fails if 200 OK response omits message id")
    void testSendVerificationOtpEmailFailsWhenMessageIdMissing() {
        mockServer.expect(requestTo(RESEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"status\":\"unknown\"}", MediaType.APPLICATION_JSON));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                emailService.sendVerificationOtpEmail(ACCOUNT_EMAIL, "Ayush", "123456", 5));

        assertTrue(ex.getMessage().contains("Resend email delivery failed"));
        mockServer.verify();
    }

    @Test
    @DisplayName("Resend REST API: Fails on HTTPS network/timeout error")
    void testSendVerificationOtpEmailFailsOnNetworkException() {
        mockServer.expect(requestTo(RESEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(request -> {
                    throw new ResourceAccessException("I/O error on POST request: Connection timed out");
                });

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                emailService.sendVerificationOtpEmail(ACCOUNT_EMAIL, "Ayush", "123456", 5));

        assertTrue(ex.getMessage().contains("HTTPS"));
        mockServer.verify();
    }

    @Test
    @DisplayName("Unconfigured email service reports false and rejects OTP send")
    void testUnconfiguredEmailServiceThrows() {
        ReflectionTestUtils.setField(emailService, "resendApiKey", "");
        ReflectionTestUtils.setField(emailService, "mailHost", "");

        assertFalse(emailService.isEmailConfigured());
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                emailService.sendVerificationOtpEmail(ACCOUNT_EMAIL, "Ayush", "123456", 5));

        assertTrue(ex.getMessage().contains("RESEND_API_KEY"));
    }

    @Test
    @DisplayName("Optional RESEND_TEST_EMAIL restricts delivery to Resend account owner")
    void testAllowedTestEmailRestriction() {
        ReflectionTestUtils.setField(emailService, "allowedTestEmail", ACCOUNT_EMAIL);

        BadRequestException blocked = assertThrows(BadRequestException.class, () ->
                emailService.sendVerificationOtpEmail("other-user@example.com", "Other", "123456", 5));
        assertTrue(blocked.getMessage().contains("Resend testing mode"));

        mockServer.expect(requestTo(RESEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.to[0]").value(ACCOUNT_EMAIL))
                .andRespond(withSuccess("{\"id\":\"re_email_allowed_1\"}", MediaType.APPLICATION_JSON));

        assertDoesNotThrow(() ->
                emailService.sendVerificationOtpEmail(ACCOUNT_EMAIL, "Owner", "123456", 5));
        mockServer.verify();
    }

    @Test
    @DisplayName("OtpChallengeServiceImpl never reports success when Resend delivery fails")
    void testOtpChallengePropagatesResendDeliveryFailure() {
        LoginOtpChallengeRepository challengeRepo = (LoginOtpChallengeRepository) Proxy.newProxyInstance(
                LoginOtpChallengeRepository.class.getClassLoader(),
                new Class<?>[]{LoginOtpChallengeRepository.class},
                (proxy, method, args) -> {
                    if ("findByEmailAndUsedAtIsNull".equals(method.getName())) {
                        return Collections.emptyList();
                    }
                    if ("save".equals(method.getName())) {
                        return args[0];
                    }
                    return null;
                }
        );

        UserRepository userRepo = (UserRepository) Proxy.newProxyInstance(
                UserRepository.class.getClassLoader(),
                new Class<?>[]{UserRepository.class},
                (proxy, method, args) -> null
        );

        RefreshTokenRepository refreshRepo = (RefreshTokenRepository) Proxy.newProxyInstance(
                RefreshTokenRepository.class.getClassLoader(),
                new Class<?>[]{RefreshTokenRepository.class},
                (proxy, method, args) -> null
        );

        OtpChallengeServiceImpl otpService = new OtpChallengeServiceImpl(
                challengeRepo,
                userRepo,
                refreshRepo,
                emailService,
                new BCryptPasswordEncoder(),
                new JwtTokenProvider()
        );
        ReflectionTestUtils.setField(otpService, "expirationMinutes", 5);
        ReflectionTestUtils.setField(otpService, "maxAttempts", 5);
        ReflectionTestUtils.setField(otpService, "resendCooldownSeconds", 60);

        User user = User.builder()
                .id(1L)
                .email(ACCOUNT_EMAIL)
                .fullName("Ayush")
                .build();

        mockServer.expect(requestTo(RESEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"statusCode\":422,\"name\":\"validation_error\",\"message\":\"Invalid sender\"}"));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                otpService.createOtpChallenge(user, ACCOUNT_EMAIL, "Ayush"));

        assertTrue(ex.getMessage().contains("422"));
        mockServer.verify();
    }
}
