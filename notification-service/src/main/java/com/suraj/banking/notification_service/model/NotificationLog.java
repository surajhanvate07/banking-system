package com.suraj.banking.notification_service.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "notification_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Links back to the transaction that triggered this notification
    @Column(nullable = false)
    private String referenceId;

    @Column(nullable = false)
    private String recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationStatus status;

    @Column(columnDefinition = "TEXT")
    private String message;

    private String failureReason;       // populated if notification itself failed

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime sentAt;


    // ── Enums ─────────────────────────────────────────────────────────────────

    public enum NotificationType {
        TRANSACTION_COMPLETED,
        TRANSACTION_FAILED,
        TRANSACTION_REVERSED
    }

    public enum NotificationStatus {
        SENT,       // email was sent successfully
        MOCKED,     // email sending disabled — logged only
        FAILED      // notification itself failed to send
    }
}
