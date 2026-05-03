package com.suraj.banking.notification_service.consumer;

import com.suraj.banking.notification_service.event.TransactionEvent;
import com.suraj.banking.notification_service.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionEventConsumer {

    private final NotificationService notificationService;

    // ── Consume transaction.completed ─────────────────────────────────────────
    @KafkaListener(topics = "${kafka.topic.transaction-completed}", groupId = "${spring.kafka.consumer.group-id}", containerFactory = "kafkaListenerContainerFactory")
    public void onTransactionCompleted(ConsumerRecord<String, TransactionEvent> record, @Header(KafkaHeaders.RECEIVED_PARTITION) int partition, @Header(KafkaHeaders.OFFSET) long offset) {

        TransactionEvent event = record.value();
        log.info("Consumed [transaction.completed] referenceId={} partition={} offset={}", event.getReferenceId(), partition, offset);

        try {
            notificationService.notifyTransactionCompleted(event);
        } catch (Exception e) {
            // Log but don't rethrow — we don't want to poison the consumer
            // In production: send to a Dead Letter Topic (DLT)
            log.error("Failed to process completed notification for [{}]: {}", event.getReferenceId(), e.getMessage());
        }
    }

    // ── Consume transaction.failed ────────────────────────────────────────────
    @KafkaListener(topics = "${kafka.topic.transaction-failed}", groupId = "${spring.kafka.consumer.group-id}", containerFactory = "kafkaListenerContainerFactory")
    public void onTransactionFailed(ConsumerRecord<String, TransactionEvent> record, @Header(KafkaHeaders.RECEIVED_PARTITION) int partition, @Header(KafkaHeaders.OFFSET) long offset) {

        TransactionEvent event = record.value();
        log.info("Consumed [transaction.failed] referenceId={} partition={} offset={}", event.getReferenceId(), partition, offset);

        try {
            notificationService.notifyTransactionFailed(event);
        } catch (Exception e) {
            log.error("Failed to process failure notification for [{}]: {}", event.getReferenceId(), e.getMessage());
        }
    }
}
