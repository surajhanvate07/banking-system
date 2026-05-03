package com.suraj.banking.fraud_detection.consumer;

import com.suraj.banking.fraud_detection.event.TransactionEvent;
import com.suraj.banking.fraud_detection.service.FraudDetectionService;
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

    private final FraudDetectionService fraudDetectionService;

    @KafkaListener(topics = "${kafka.topic.transaction-completed}", groupId = "${spring.kafka.consumer.group-id}", containerFactory = "kafkaListenerContainerFactory")
    public void onTransactionCompleted(ConsumerRecord<String, TransactionEvent> record, @Header(KafkaHeaders.RECEIVED_PARTITION) int partition, @Header(KafkaHeaders.OFFSET) long offset) {

        TransactionEvent event = record.value();
        log.info("Consumed [transaction.completed] referenceId={} partition={} offset={}", event.getReferenceId(), partition, offset);

        try {
            fraudDetectionService.assess(event);
        } catch (Exception e) {
            // Never rethrow — would cause infinite retry loop
            // Production: route to Dead Letter Topic
            log.error("Fraud assessment failed for [{}]: {}", event.getReferenceId(), e.getMessage());
        }
    }
}
