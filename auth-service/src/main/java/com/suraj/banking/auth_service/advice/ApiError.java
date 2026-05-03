package com.suraj.banking.auth_service.advice;

import lombok.Data;
import org.springframework.http.HttpStatusCode;

import java.time.LocalDateTime;

@Data
public class ApiError {
    private LocalDateTime timestamp;
    private String message;
    private int status;
    private String path;


    public ApiError() {
        this.timestamp = LocalDateTime.now();
    }

    public ApiError(String message, HttpStatusCode statusCode) {
        this();
        this.message = message;
        this.status = statusCode.value();
    }

    public ApiError(String message, HttpStatusCode statusCode, String path) {
        this(message, statusCode);
        this.path = path;
    }
}

