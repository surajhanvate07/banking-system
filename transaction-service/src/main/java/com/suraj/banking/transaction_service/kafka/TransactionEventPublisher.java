package com.suraj.banking.transaction_service.kafka;

import com.suraj.banking.transaction_service.event.TransactionEvent;
import com.suraj.banking.transaction_service.model.Transaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionEventPublisher {

    private final KafkaTemplate<String, TransactionEvent> kafkaTemplate;

    @Value("${kafka.topic.transaction-completed}")
    private String transactionCompletedTopic;

    @Value("${kafka.topic.transaction-failed}")
    private String transactionFailedTopic;

    // ── Publish completed event ───────────────────────────────────────────────
    public void publishTransactionCompleted(Transaction transaction) {
        TransactionEvent transactionEvent = TransactionEvent.from(transaction);
        publish(transactionCompletedTopic, transactionEvent);
    }

    // ── Publish failed event ──────────────────────────────────────────────────
    public void publishTransactionFailed(Transaction transaction) {
        TransactionEvent transactionEvent = TransactionEvent.from(transaction);
        publish(transactionFailedTopic, transactionEvent);
    }

    // ── Internal publish with async callback ─────────────────────────────────
    private void publish(String topic, TransactionEvent event) {
        // Use referenceId as the Kafka key — ensures all events for the same
        // transaction go to the same partition (ordering guarantee)
        CompletableFuture<SendResult<String, TransactionEvent>> resultCompletableFuture = kafkaTemplate.send(topic, event.getReferenceId(), event);

        resultCompletableFuture.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish event [{}] to topic [{}]: {}", event.getReferenceId(), topic, ex.getMessage());
            } else {
                log.info("Published event [{}] to topic [{}] partition [{}] offset [{}]",
                        event.getReferenceId(), topic, result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
            }
        });
    }
}
