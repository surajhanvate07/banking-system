package com.suraj.banking.fraud_detection.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "fraud.rules")
public class FraudRulesConfig {
    private double largeAmountThreshold = 50000;

    private int velocityMaxTransactions = 5;

    private int velocityWindowMinutes = 10;
}
