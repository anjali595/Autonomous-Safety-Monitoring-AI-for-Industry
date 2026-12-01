package com.industrialguard.exception;

public class MlIntegrationException extends RuntimeException {
    private final int status;

    public MlIntegrationException(String message, int status) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
