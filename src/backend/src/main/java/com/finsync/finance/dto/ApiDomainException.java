package com.finsync.finance.dto;

import java.util.Map;
import org.springframework.http.HttpStatus;

public class ApiDomainException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Map<String, Object> details;

    public ApiDomainException(HttpStatus status, String code, String message) {
        this(status, code, message, Map.of());
    }

    public ApiDomainException(
        HttpStatus status,
        String code,
        String message,
        Map<String, Object> details
    ) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details == null ? Map.of() : details;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, Object> getDetails() {
        return details;
    }
}
