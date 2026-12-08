package com.taskflow.notification;

import com.taskflow.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final AppProperties appProperties;

    public EmailNotificationService(ObjectProvider<JavaMailSender> mailSenderProvider, AppProperties appProperties) {
        this.mailSenderProvider = mailSenderProvider;
        this.appProperties = appProperties;
    }

    public boolean sendEmail(String to, String subject, String body) {
        if (!appProperties.getMail().isEnabled()) {
            log.info("Email sending disabled (MAIL_ENABLED=false). Simulated email to={} subject={}", to, subject);
            return false;
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            log.warn("JavaMailSender bean unavailable; cannot send email to={}", to);
            return false;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(appProperties.getMail().getFrom());
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
            log.info("Sent email notification to={} subject={}", to, subject);
            return true;
        } catch (Exception ex) {
            log.error("Failed to send email to={} subject={}: {}", to, subject, ex.getMessage());
            return false;
        }
    }
}
