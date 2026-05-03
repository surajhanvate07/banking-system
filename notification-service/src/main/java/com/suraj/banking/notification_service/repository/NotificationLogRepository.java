package com.suraj.banking.notification_service.repository;

import com.suraj.banking.notification_service.model.NotificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    List<NotificationLog> findByReferenceId(String referenceId);

    List<NotificationLog> findByRecipient(String recipient);

}