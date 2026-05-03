package com.suraj.banking.notification_service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

@Configuration
public class MailConfig {

    // Real JavaMailSender — only created when mail is enabled
    @Bean
    @ConditionalOnProperty(name = "notification.mail.enabled", havingValue = "true")
    public JavaMailSender realMailSender(
            @Value("${spring.mail.host}") String host,
            @Value("${spring.mail.port}") int port,
            @Value("${spring.mail.username}") String username,
            @Value("${spring.mail.password}") String password) {

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword(password);

        var props = sender.getJavaMailProperties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        return sender;
    }

    // Mock JavaMailSender — created when mail is disabled (development mode)
    @Bean
    @ConditionalOnProperty(name = "notification.mail.enabled", havingValue = "false", matchIfMissing = true)
    public JavaMailSender mockMailSender() {
        // Returns a no-op sender — NotificationService checks the flag
        // before calling it so this bean is never actually invoked
        return new JavaMailSenderImpl();
    }
}
