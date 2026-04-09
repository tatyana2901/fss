package com.fss.fss.dto;

import lombok.Getter;

import java.time.Instant;

@Getter
public class ErrorResponse {

    private Instant timestamp;
    private int status;
    private String message;

    public ErrorResponse(int status, String message) {
        this.timestamp = Instant.now();
        this.status = status;
        this.message = message;
    }
}

