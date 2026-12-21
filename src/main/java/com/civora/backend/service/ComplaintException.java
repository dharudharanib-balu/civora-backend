package com.civora.backend.service;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Map;

@Getter
public class ComplaintException extends RuntimeException {

    private final HttpStatus status;
    private final Map<String, String> fieldErrors;

    public ComplaintException(HttpStatus status, String message) {
        super(message);
        this.status = status;
        this.fieldErrors = null;
    }

    public ComplaintException(HttpStatus status, String message, Map<String, String> fieldErrors) {
        super(message);
        this.status = status;
        this.fieldErrors = fieldErrors;
    }
}
