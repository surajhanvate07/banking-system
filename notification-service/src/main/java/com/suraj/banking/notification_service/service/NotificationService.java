package com.suraj.banking.notification_service.service;

import com.suraj.banking.notification_service.event.TransactionEvent;
import com.suraj.banking.notification_service.model.NotificationLog;
import com.suraj.banking.notification_service.repository.NotificationLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationLogRepository notificationLogRepository;
    private final JavaMailSender javaMailSender;

    @Value("${notification.mail.enabled}")
    private boolean mailEnabled;

    @Value("${notification.mail.from}")
    private String fromAddress;

    // ── Notify Transaction Completed ──────────────────────────────────────────
    public void notifyTransactionCompleted(TransactionEvent event) {
        String message = buildCompletedMessage(event);
        sendNotification(
                event.getReferenceId(),
                event.getInitiatedBy(),
                NotificationLog.NotificationType.TRANSACTION_COMPLETED,
                message
        );
    }

    // ── Notify Transaction Failed ─────────────────────────────────────────────
    public void notifyTransactionFailed(TransactionEvent event) {
        String message = buildFailedMessage(event);
        sendNotification(
                event.getReferenceId(),
                event.getInitiatedBy(),
                NotificationLog.NotificationType.TRANSACTION_FAILED,
                message
        );
    }

    // ── Core send method ──────────────────────────────────────────────────────
    private void sendNotification(String referenceId, String recipient, NotificationLog.NotificationType type, String message) {
        NotificationLog.NotificationStatus status;

        if (mailEnabled) {
            // Real email sending
            try {
                SimpleMailMessage mail = new SimpleMailMessage();
                mail.setFrom(fromAddress);
                mail.setTo(recipient);
                mail.setSubject(buildSubject(type));
                mail.setText(message);
                javaMailSender.send(mail);

                status = NotificationLog.NotificationStatus.SENT;
                log.info("Email sent to [{}] for transaction [{}]", recipient, referenceId);
            } catch (Exception e) {
                status = NotificationLog.NotificationStatus.FAILED;
                log.error("Failed to send email to [{}] for transaction [{}]: {}",
                        recipient, referenceId, e.getMessage());
                saveLog(referenceId, recipient, type, status, message, e.getMessage());
                return;
            }
        } else {
            // Mock mode — just log it, don't send real email
            // This is the default for development
            status = NotificationLog.NotificationStatus.MOCKED;
            log.info("===== [MOCK NOTIFICATION] =====");
            log.info("To      : {}", recipient);
            log.info("Subject : {}", buildSubject(type));
            log.info("Message : {}", message);
            log.info("================================");
        }
        saveLog(referenceId, recipient, type, status, message, null);
    }

    // ── Save notification to DB ───────────────────────────────────────────────
    private void saveLog(String referenceId, String recipient, NotificationLog.NotificationType type, NotificationLog.NotificationStatus status, String message, String failureReason) {
        NotificationLog notificationLog = NotificationLog.builder()
                .referenceId(referenceId)
                .recipient(recipient)
                .type(type)
                .status(status)
                .message(message)
                .failureReason(failureReason)
                .build();

        notificationLogRepository.save(notificationLog);
    }

    // ── Message builders ──────────────────────────────────────────────────────
    private String buildCompletedMessage(TransactionEvent event) {
        return String.format("""
                        Dear %s,
                        
                        Your transaction has been completed successfully.
                        
                        Transaction Reference : %s
                        Amount                : %s %s
                        From Account          : %s
                        To Account            : %s
                        Description           : %s
                        Date                  : %s
                        
                        Thank you for banking with FinFlow.
                        
                        Regards,
                        FinFlow Team
                        """,
                event.getInitiatedBy(),
                event.getReferenceId(),
                event.getCurrency(), event.getAmount(),
                event.getSourceAccountNumber(),
                event.getDestinationAccountNumber(),
                event.getDescription() != null ? event.getDescription() : "N/A",
                event.getOccurredAt()
        );
    }

    private String buildFailedMessage(TransactionEvent event) {
        return String.format("""
                        Dear %s,
                        
                        Unfortunately, your transaction could not be processed.
                        
                        Transaction Reference : %s
                        Amount                : %s %s
                        From Account          : %s
                        To Account            : %s
                        Reason                : %s
                        Date                  : %s
                        
                        Please contact support if you need assistance.
                        
                        Regards,
                        FinFlow Team
                        """,
                event.getInitiatedBy(),
                event.getReferenceId(),
                event.getCurrency(), event.getAmount(),
                event.getSourceAccountNumber(),
                event.getDestinationAccountNumber(),
                event.getFailureReason() != null ? event.getFailureReason() : "Unknown error",
                event.getOccurredAt()
        );
    }

    private String buildSubject(NotificationLog.NotificationType type) {
        return switch (type) {
            case TRANSACTION_COMPLETED -> "FinFlow — Transaction Successful";
            case TRANSACTION_FAILED -> "FinFlow — Transaction Failed";
            case TRANSACTION_REVERSED -> "FinFlow — Transaction Reversed";
        };
    }
}
