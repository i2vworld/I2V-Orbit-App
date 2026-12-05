package com.attendance.management.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Sends the HR notification after an Admin user transaction commits. */
@Component
@ConditionalOnProperty(
        prefix = "app.notifications.user-change",
        name = "enabled",
        havingValue = "true")
public class HrUserChangeMailListener {

    private static final Logger log = LoggerFactory.getLogger(HrUserChangeMailListener.class);
    private static final DateTimeFormatter SENT_AT_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a z");
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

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

        String sentAt = ZonedDateTime.now(INDIA).format(SENT_AT_FORMAT);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    message, true, StandardCharsets.UTF_8.name());
            helper.setTo(recipient);
            helper.setFrom(senderAddress);
            helper.setSubject(subject(event));
            helper.setText(buildPlainText(event, sentAt), buildHtml(event, sentAt));
            mailSender.send(message);
            log.info("HR user-change notification sent for {} ({})",
                    event.name(), event.action());
        } catch (MailException | MessagingException | IllegalArgumentException ex) {
            // The user transaction has already committed; email failure must
            // not make the successful Admin save appear to have failed.
            log.error("Could not send HR user-change notification for {} ({})",
                    event.name(), event.action(), ex);
        }
    }

    private String subject(UserChangeEvent event) {
        return "GroundOps Admin | " + safeHeader(event.action()) + " | "
                + safeHeader(event.name());
    }

    private String buildPlainText(UserChangeEvent event, String sentAt) {
        StringBuilder body = new StringBuilder()
                .append("Hello HR team,\n\n")
                .append("A user record was changed in the GroundOps Admin workspace.\n\n")
                .append("Name: ").append(value(event.name())).append('\n')
                .append("Username: ").append(value(event.userName())).append('\n')
                .append("Action: ").append(value(event.action())).append('\n')
                .append("Changed by: Admin\n")
                .append("Time: ").append(sentAt).append("\n\n")
                .append("Changes:\n");

        if (event.changes().isEmpty()) {
            body.append("- User record saved.\n");
        } else {
            event.changes().forEach(change -> body.append("- ").append(value(change)).append('\n'));
        }

        return body.append("\nThis is an automated notification from GroundOps Admin. "
                + "Please do not reply to this message.\n").toString();
    }

    private String buildHtml(UserChangeEvent event, String sentAt) {
        String name = html(event.name());
        String username = html(event.userName());
        String action = html(event.action());
        String safeSentAt = html(sentAt);

        StringBuilder changes = new StringBuilder();
        if (event.changes().isEmpty()) {
            changes.append(row("User record", "Saved"));
        } else {
            for (String change : event.changes()) {
                changes.append(changeRow(change));
            }
        }

        return "<!doctype html>"
                + "<html><body style=\"margin:0;padding:0;background:#f4f7f4;"
                + "font-family:Arial,Helvetica,sans-serif;color:#1d2b23;\">"
                + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" "
                + "style=\"background:#f4f7f4;padding:28px 12px;\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" "
                + "style=\"max-width:640px;background:#ffffff;border:1px solid #dfe9e1;"
                + "border-radius:16px;overflow:hidden;\">"
                + "<tr><td style=\"background:#1d6b48;padding:22px 26px;\">"
                + "<div style=\"color:#ffffff;font-size:20px;font-weight:700;"
                + "letter-spacing:-0.4px;\">i2v&nbsp; GroundOps</div>"
                + "<div style=\"color:#c8e6d2;font-size:10px;font-weight:700;"
                + "letter-spacing:1.6px;margin-top:8px;text-transform:uppercase;\">"
                + "Admin notification</div></td></tr>"
                + "<tr><td style=\"padding:28px 26px 10px;\">"
                + "<div style=\"font-size:10px;font-weight:700;letter-spacing:1.5px;"
                + "color:#4f8668;text-transform:uppercase;\">User administration</div>"
                + "<h1 style=\"font-size:24px;line-height:1.2;margin:8px 0 10px;"
                + "color:#17251d;\">" + action + "</h1>"
                + "<p style=\"font-size:14px;line-height:1.6;color:#627169;margin:0;\">"
                + "Hello HR team, a user record was changed in the GroundOps Admin workspace."
                + "</p></td></tr>"
                + "<tr><td style=\"padding:18px 26px 0;\">"
                + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" "
                + "style=\"background:#f3f8f4;border:1px solid #e1ece4;border-radius:12px;\">"
                + row("Name", name)
                + row("Username", username)
                + row("Changed by", "Admin")
                + row("Time", safeSentAt)
                + "</table></td></tr>"
                + "<tr><td style=\"padding:24px 26px 8px;\">"
                + "<h2 style=\"font-size:13px;line-height:1.3;color:#1d2b23;margin:0 0 10px;\">"
                + "What changed</h2>"
                + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" "
                + "style=\"font-size:13px;line-height:1.55;color:#405149;\">"
                + changes + "</table></td></tr>"
                + "<tr><td style=\"padding:18px 26px 28px;border-top:1px solid #edf2ee;\">"
                + "<p style=\"font-size:12px;line-height:1.6;color:#7a8980;margin:0;\">"
                + "This is an automated notification from GroundOps Admin. "
                + "Please do not reply to this message.</p></td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    private static String row(String label, String value) {
        return "<tr><td style=\"padding:11px 14px;border-bottom:1px solid #e1ece4;"
                + "font-size:12px;color:#6b7b71;width:120px;vertical-align:top;\">"
                + html(label) + "</td><td style=\"padding:11px 14px;border-bottom:1px solid "
                + "#e1ece4;font-size:13px;color:#1d2b23;font-weight:600;vertical-align:top;\">"
                + html(value) + "</td></tr>";
    }

    private static String changeRow(String change) {
        String value = value(change);
        int separator = value.indexOf(':');
        String label = separator > 0 ? value.substring(0, separator).trim() : "Change";
        String detail = separator > 0 ? value.substring(separator + 1).trim() : value;
        return "<tr><td style=\"padding:7px 0;color:#6b7b71;width:120px;vertical-align:top;\">"
                + html(label) + "</td><td style=\"padding:7px 0;color:#1d2b23;"
                + "font-weight:600;vertical-align:top;\">" + html(detail) + "</td></tr>";
    }

    private static String html(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value);
    }

    private static String value(String value) {
        return value == null || value.isBlank() ? "—" : value.trim();
    }

    private static String safeHeader(String value) {
        return value(value).replaceAll("[\\r\\n]", " ");
    }
}
