package com.attendance.management.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;

/** Sends the standard HR notification after an Admin user transaction commits. */
@Component
@ConditionalOnProperty(
        prefix = "app.notifications.user-change",
        name = "enabled",
        havingValue = "true")
public class HrUserChangeMailListener {

    private static final Logger log = LoggerFactory.getLogger(HrUserChangeMailListener.class);
    private static final DateTimeFormatter SENT_AT_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a z");

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String recipient;
    private final String senderAddress;

    public HrUserChangeMailListener(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.notifications.user-change.recipient:hr@i2vworld.com}")
                    String recipient,
            @Value("${app.notifications.user-change.from:${spring.mail.username:}}")
                    String senderAddress) {
        this.mailSenderProvider = mailSenderProvider;
        this.recipient = recipient;
        this.senderAddress = senderAddress;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(UserChangeEvent event) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.warn("User-change email is enabled but SMTP is not configured; "
                    + "HR notification for {} was not sent", event.userName());
            return;
        }

        if (senderAddress == null || senderAddress.isBlank()) {
            log.warn("User-change email is enabled but no sender address is configured; "
                    + "HR notification for {} was not sent", event.userName());
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(recipient);
        message.setFrom(senderAddress);
        message.setSubject("GroundOps user change: " + event.action() + " — " + event.name());
        message.setText(buildBody(event));

        try {
            mailSender.send(message);
            log.info("HR user-change notification sent for {} ({})",
                    event.name(), event.action());
        } catch (MailException | IllegalArgumentException ex) {
            // The user transaction has already committed; email failure must
            // not make the successful Admin save appear to have failed.
            log.error("Could not send HR user-change notification for {} ({})",
                    event.name(), event.action(), ex);
        }
    }

    private String buildBody(UserChangeEvent event) {
        StringBuilder body = new StringBuilder()
                .append("A user record was changed in the GroundOps Admin workspace.\n\n")
                .append("Name: ").append(event.name()).append('\n')
                .append("Username: ").append(event.userName()).append('\n')
                .append("Change: ").append(event.action()).append("\n\n")
                .append("Details:\n");

        if (event.changes().isEmpty()) {
            body.append("- User record saved.\n");
        } else {
            event.changes().forEach(change -> body.append("- ").append(change).append('\n'));
        }

        body.append("\nChanged by: Admin\n")
                .append("Time: ")
                .append(ZonedDateTime.now(ZoneId.of("Asia/Kolkata")).format(SENT_AT_FORMAT))
                .append("\n\nThis is an automated notification.");
        return body.toString();
    }
}
