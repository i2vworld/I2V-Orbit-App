package com.organization.sso.password;

import com.organization.sso.config.SsoProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class PasswordResetMailer {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetMailer.class);

    private final JavaMailSender mailSender;
    private final SsoProperties properties;
    private final String mailHost;

    public PasswordResetMailer(JavaMailSender mailSender,
                               SsoProperties properties,
                               @Value("${spring.mail.host:}") String mailHost) {
        this.mailSender = mailSender;
        this.properties = properties;
        this.mailHost = mailHost;
    }

    public boolean send(String recipient, String displayName, String resetToken) {
        if (mailHost == null || mailHost.isBlank() || recipient == null || recipient.isBlank()) {
            log.warn("Password reset email was not sent because SMTP is not configured or the user has no email.");
            return false;
        }
        String resetUrl = properties.getIssuer() + "/sso/reset-password?token=" + resetToken;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.getMail().getFrom());
        message.setTo(recipient);
        message.setSubject(properties.getMail().getPasswordResetSubject());
        message.setText("""
                Hello %s,

                A password reset was requested for your organization account.

                Open this link within %d minutes to set a new password:
                %s

                If you did not request this change, you can ignore this message. Your current
                password remains active until the link is used.

                Organization Identity
                """.formatted(
                displayName == null || displayName.isBlank() ? "user" : displayName,
                properties.getSecurity().getPassword().getResetTokenTtl().toMinutes(),
                resetUrl));
        try {
            mailSender.send(message);
            return true;
        } catch (RuntimeException ex) {
            log.warn("Password reset email could not be sent: {}", ex.getMessage());
            return false;
        }
    }
}
