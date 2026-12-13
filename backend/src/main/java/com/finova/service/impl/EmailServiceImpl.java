package com.finova.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.exception.BadRequestException;
import com.finova.service.EmailService;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailServiceImpl.class);
    private static final String DEFAULT_RESEND_API_URL = "https://api.resend.com/emails";
    private static final String DEFAULT_RESEND_FROM = "onboarding@resend.dev";

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${app.mail.from:onboarding@resend.dev}")
    private String fromEmail;

    @Value("${app.mail.from-name:FINOVA Team}")
    private String fromName;

    @Value("${app.mail.resend.api-key:}")
    private String resendApiKey;

    @Value("${app.mail.resend.from-email:onboarding@resend.dev}")
    private String resendFromEmail;

    @Value("${app.mail.resend.api-url:" + DEFAULT_RESEND_API_URL + "}")
    private String resendApiUrl;

    @Value("${app.mail.resend.allowed-test-email:}")
    private String allowedTestEmail;

    @Autowired
    public EmailServiceImpl(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this(mailSenderProvider, createDefaultRestTemplate(), new ObjectMapper());
    }

    EmailServiceImpl(ObjectProvider<JavaMailSender> mailSenderProvider,
                     RestTemplate restTemplate,
                     ObjectMapper objectMapper) {
        this.mailSenderProvider = mailSenderProvider;
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    private static RestTemplate createDefaultRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(15_000);
        return new RestTemplate(factory);
    }

    @Override
    public boolean isEmailConfigured() {
        return isResendConfigured() || isSmtpConfigured();
    }

    private boolean isResendConfigured() {
        return hasValidConfigValue(resendApiKey) && !resendApiKey.startsWith("re_your_");
    }

    private boolean isSmtpConfigured() {
        return hasValidConfigValue(mailHost) && mailSenderProvider != null && mailSenderProvider.getIfAvailable() != null;
    }

    private boolean hasValidConfigValue(String value) {
        return value != null
                && !value.isBlank()
                && !value.contains("YOUR_")
                && !value.startsWith("${");
    }

    @Override
    public void sendVerificationOtpEmail(String toEmail, String fullName, String otp, int expiryMinutes) {
        String cleanRecipientEmail = normalizeAndValidateRecipient(toEmail);
        String recipientName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Student";
        String subject = "FINOVA – Your Email Verification Code";

        String plainText = "Hello " + recipientName + ",\n\n"
                + "Welcome to FINOVA!\n\n"
                + "Your email verification code is:\n\n"
                + otp + "\n\n"
                + "This code expires in " + expiryMinutes + " minutes.\n\n"
                + "If you did not request this verification, please ignore this email.\n\n"
                + "Regards,\n"
                + "FINOVA Team\n"
                + "Smart Money. Smarter Future.";

        String htmlBody = buildOtpEmailHtml(recipientName, otp, expiryMinutes);

        deliverEmail(cleanRecipientEmail, subject, plainText, htmlBody);
        log.info("Successfully dispatched verification OTP email to {}", maskEmail(cleanRecipientEmail));
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String fullName, String resetToken) {
        if (!isEmailConfigured()) {
            throw new BadRequestException(
                "Email delivery service is currently not configured on this server. " +
                "Please configure RESEND_API_KEY in the environment variables."
            );
        }

        String cleanRecipientEmail = normalizeAndValidateRecipient(toEmail);
        String recipientName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Student";
        String subject = "FINOVA – Password Reset Request";
        String resetUrl = "http://localhost:8080/reset-password?token=" + resetToken;

        String plainText = "Hello " + recipientName + ",\n\n"
                + "You recently requested to reset the password for your FINOVA account.\n"
                + "Please use the following link to choose a new password:\n\n"
                + resetUrl + "\n\n"
                + "This link will expire in 1 hour.\n\n"
                + "If you did not request a password reset, please ignore this email.\n\n"
                + "Regards,\n"
                + "FINOVA Team\n"
                + "Smart Money. Smarter Future.";

        String htmlBody = "<p>Hello " + escapeHtml(recipientName) + ",</p>"
                + "<p>You recently requested to reset the password for your FINOVA account.</p>"
                + "<p><a href=\"" + escapeHtml(resetUrl) + "\">Reset Password</a></p>"
                + "<p>This link will expire in 1 hour.</p>"
                + "<p>Regards,<br/>FINOVA Team</p>";

        deliverEmail(cleanRecipientEmail, subject, plainText, htmlBody);
        log.info("Successfully dispatched password reset email to {}", maskEmail(cleanRecipientEmail));
    }

    @Override
    public void sendAlertEmail(String toEmail, String fullName, String subject, String bodyText) {
        if (!isEmailConfigured() || toEmail == null || toEmail.isBlank()) {
            return;
        }
        try {
            String cleanRecipientEmail = normalizeAndValidateRecipient(toEmail);
            String recipientName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : "Investor";
            String plainText = "Hello " + recipientName + ",\n\n"
                    + bodyText + "\n\n"
                    + "Manage alert settings anytime inside FINOVA 2.0.\n\n"
                    + "Regards,\nFINOVA Team";
            String htmlBody = "<p>Hello " + escapeHtml(recipientName) + ",</p>"
                    + "<p>" + escapeHtml(bodyText).replace("\n", "<br/>") + "</p>"
                    + "<p style=\"color:#858392;font-size:12px;\">Manage your alert preferences anytime in FINOVA Settings.</p>";
            deliverEmail(cleanRecipientEmail, subject, plainText, htmlBody);
        } catch (Exception ex) {
            log.warn("Optional alert email skipped for {}: {}", maskEmail(toEmail), ex.getMessage());
        }
    }

    private void deliverEmail(String toEmail, String subject, String plainText, String htmlBody) {
        if (isResendConfigured()) {
            sendViaResend(toEmail, subject, plainText, htmlBody);
            return;
        }

        if (isSmtpConfigured()) {
            sendViaSmtp(toEmail, subject, plainText, htmlBody);
            return;
        }

        throw new BadRequestException(
            "Email delivery service is currently not configured on this server. " +
            "Please configure RESEND_API_KEY and RESEND_FROM_EMAIL (or SMTP MAIL_HOST) in the environment variables."
        );
    }

    private void sendViaResend(String toEmail, String subject, String plainText, String htmlBody) {
        enforceResendTestRecipientIfConfigured(toEmail);

        String endpoint = (resendApiUrl != null && !resendApiUrl.isBlank())
                ? resendApiUrl.trim()
                : DEFAULT_RESEND_API_URL;
        if (!endpoint.toLowerCase().startsWith("https://")) {
            throw new BadRequestException("Resend API URL must use HTTPS (port 443).");
        }

        String sender = resolveResendFromAddress();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        headers.setBearerAuth(resendApiKey.trim());
        headers.set("User-Agent", "FINOVA-Backend/1.0");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("from", sender);
        payload.put("to", List.of(toEmail));
        payload.put("subject", subject);
        payload.put("html", htmlBody);
        payload.put("text", plainText);

        try {
            String jsonBody = objectMapper.writeValueAsString(payload);
            HttpEntity<String> requestEntity = new HttpEntity<>(jsonBody, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(endpoint, requestEntity, String.class);

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new BadRequestException("Resend API returned unexpected status: " + response.getStatusCode());
            }

            String responseBody = response.getBody();
            if (responseBody == null || responseBody.isBlank()) {
                throw new BadRequestException("Resend API returned an empty response; email delivery could not be confirmed.");
            }

            JsonNode root = objectMapper.readTree(responseBody);
            String messageId = root.path("id").asText("");
            if (messageId.isBlank()) {
                String errorMsg = root.path("message").asText("Missing delivery message ID from Resend API.");
                throw new BadRequestException("Resend email delivery failed: " + errorMsg);
            }

            log.debug("Resend accepted email delivery for {} (id={})", maskEmail(toEmail), messageId);
        } catch (BadRequestException bre) {
            throw bre;
        } catch (HttpStatusCodeException ex) {
            String apiMessage = extractResendErrorMessage(ex.getResponseBodyAsString());
            log.error("Resend API HTTP {} delivering email to {}: {}",
                    ex.getStatusCode().value(), maskEmail(toEmail), apiMessage);
            throw new BadRequestException("Failed to deliver email via Resend (" + ex.getStatusCode().value() + "): " + apiMessage);
        } catch (RestClientException ex) {
            log.error("Resend HTTPS connection error delivering email to {}: {}", maskEmail(toEmail), ex.getMessage());
            throw new BadRequestException("Unable to reach Resend email service over HTTPS. Please try again later.");
        } catch (Exception ex) {
            log.error("Unexpected error delivering email via Resend to {}: {}", maskEmail(toEmail), ex.getMessage());
            throw new BadRequestException("Failed to deliver verification email via Resend: " + ex.getMessage());
        }
    }

    private void enforceResendTestRecipientIfConfigured(String toEmail) {
        if (hasValidConfigValue(allowedTestEmail)) {
            String allowed = allowedTestEmail.trim();
            if (!allowed.equalsIgnoreCase(toEmail)) {
                log.warn("Blocked test email to {} because RESEND_TEST_EMAIL restricts testing delivery to {}",
                        maskEmail(toEmail), maskEmail(allowed));
                throw new BadRequestException(
                    "Resend testing mode without a custom domain only allows sending to your Resend account email (" +
                    maskEmail(allowed) + ")."
                );
            }
        }
    }

    private String resolveResendFromAddress() {
        String configuredFrom = hasValidConfigValue(resendFromEmail)
                ? resendFromEmail.trim()
                : (hasValidConfigValue(fromEmail) ? fromEmail.trim() : DEFAULT_RESEND_FROM);

        if (configuredFrom.contains("<") && configuredFrom.contains(">")) {
            return configuredFrom;
        }
        if (hasValidConfigValue(fromName)) {
            return fromName.trim() + " <" + configuredFrom + ">";
        }
        return configuredFrom;
    }

    private String extractResendErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "No error details returned by Resend API.";
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String message = root.path("message").asText("");
            String name = root.path("name").asText("");
            if (!message.isBlank()) {
                return name.isBlank() ? message : name + ": " + message;
            }
        } catch (Exception ignored) {
            // Fall back to sanitized raw body snippet if not JSON
        }
        return responseBody.length() > 300 ? responseBody.substring(0, 300) : responseBody;
    }

    private void sendViaSmtp(String toEmail, String subject, String plainText, String htmlBody) {
        JavaMailSender mailSender = mailSenderProvider != null ? mailSenderProvider.getIfAvailable() : null;
        if (mailSender == null) {
            throw new BadRequestException("SMTP JavaMailSender bean is unavailable. Please check mail server settings.");
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED, StandardCharsets.UTF_8.name());

            helper.setFrom(new InternetAddress(fromEmail, fromName));
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(plainText, htmlBody);

            mailSender.send(message);
        } catch (Exception ex) {
            log.error("Failed to deliver email via SMTP to {}: {}", maskEmail(toEmail), ex.getMessage());
            throw new BadRequestException("Failed to deliver verification email to " + toEmail + ". " + ex.getMessage());
        }
    }

    private String normalizeAndValidateRecipient(String toEmail) {
        if (toEmail == null || toEmail.isBlank() || !toEmail.contains("@")) {
            throw new BadRequestException("A valid recipient email address is required for email verification.");
        }
        return toEmail.trim();
    }

    private String buildOtpEmailHtml(String recipientName, String otp, int expiryMinutes) {
        return "<!DOCTYPE html>"
                + "<html>"
                + "<head><meta charset='UTF-8'><title>FINOVA Email Verification</title></head>"
                + "<body style='font-family: -apple-system, BlinkMacSystemFont, \"Segoe UI\", Roboto, sans-serif; background-color: #F8F9FA; margin: 0; padding: 32px 16px;'>"
                + "  <table width='100%' border='0' cellspacing='0' cellpadding='0' style='max-width: 520px; margin: 0 auto; background-color: #ffffff; border-radius: 24px; border: 1px solid #E2E8F0; box-shadow: 0 4px 12px rgba(0,0,0,0.03); overflow: hidden;'>"
                + "    <tr>"
                + "      <td style='padding: 36px 36px 20px 36px; text-align: center; border-bottom: 1px solid #F1F5F9;'>"
                + "        <div style='display: inline-block; width: 44px; height: 44px; line-height: 44px; border-radius: 14px; background-color: #9B87F5; color: #ffffff; font-weight: 900; font-size: 22px; text-align: center;'>F</div>"
                + "        <div style='font-size: 20px; font-weight: 800; color: #1E293B; letter-spacing: -0.5px; margin-top: 10px;'>FINOVA</div>"
                + "        <div style='font-size: 11px; font-weight: 600; color: #64748B; text-transform: uppercase; letter-spacing: 1px;'>Smart Money. Smarter Future.</div>"
                + "      </td>"
                + "    </tr>"
                + "    <tr>"
                + "      <td style='padding: 32px 36px; color: #334155; font-size: 14px; line-height: 1.6;'>"
                + "        <h2 style='font-size: 18px; font-weight: 800; color: #0F172A; margin: 0 0 12px 0;'>Verify Your Email Address</h2>"
                + "        <p style='margin: 0 0 16px 0;'>Hello <strong>" + escapeHtml(recipientName) + "</strong>,</p>"
                + "        <p style='margin: 0 0 20px 0;'>Welcome to FINOVA!</p>"
                + "        <p style='margin: 0 0 12px 0;'>Your email verification code is:</p>"
                + "        <div style='background-color: #FAF5FF; border: 1px solid #E9D5FF; border-radius: 16px; padding: 20px; text-align: center; margin: 0 0 20px 0;'>"
                + "          <span style='font-size: 36px; font-weight: 800; letter-spacing: 10px; color: #7E22CE; font-family: monospace; display: inline-block; padding-left: 10px;'>" + escapeHtml(otp) + "</span>"
                + "        </div>"
                + "        <p style='font-size: 13px; color: #64748B; margin: 0 0 20px 0; text-align: center;'>"
                + "          ⏱ This code expires in <strong>" + expiryMinutes + " minutes</strong>."
                + "        </p>"
                + "        <p style='font-size: 12px; color: #94A3B8; margin: 0 0 24px 0;'>"
                + "          If you did not request this verification, please ignore this email."
                + "        </p>"
                + "        <div style='border-top: 1px solid #F1F5F9; padding-top: 16px; font-size: 13px; color: #475569;'>"
                + "          Regards,<br/><strong>FINOVA Team</strong><br/><span style='color: #64748B; font-size: 11px;'>Smart Money. Smarter Future.</span>"
                + "        </div>"
                + "      </td>"
                + "    </tr>"
                + "    <tr>"
                + "      <td style='padding: 20px 36px; background-color: #F8FAFC; text-align: center; border-top: 1px solid #F1F5F9; font-size: 11px; color: #94A3B8;'>"
                + "        &copy; 2026 FINOVA Platform &bull; Smart Money Management"
                + "      </td>"
                + "    </tr>"
                + "  </table>"
                + "</body>"
                + "</html>";
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;");
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "email";
        String[] parts = email.split("@");
        String name = parts[0];
        String domain = parts[1];
        if (name.length() <= 2) {
            return name.charAt(0) + "***@" + domain;
        }
        return name.charAt(0) + "***" + name.charAt(name.length() - 1) + "@" + domain;
    }
}
