package com.kiefer.arzttermin.service.pvs;

public class PvsConnectorException extends RuntimeException {
    private final PvsConnectorFailure failure;

    /**
     * Compatibility constructor for deployment connectors. The supplied text
     * is deliberately discarded because it may contain credentials or patient data.
     */
    public PvsConnectorException(String message) {
        this(PvsConnectorFailure.TECHNICAL_FAILURE);
    }

    public PvsConnectorException(String message, Throwable cause) {
        this(PvsConnectorFailure.TECHNICAL_FAILURE, cause);
    }

    public PvsConnectorException(PvsConnectorFailure failure) {
        super(failure.safeMessage());
        this.failure = failure;
    }

    public PvsConnectorException(PvsConnectorFailure failure, Throwable cause) {
        super(failure.safeMessage(), cause);
        this.failure = failure;
    }

    public PvsConnectorFailure failure() {
        return failure;
    }

    public String safeMessage() {
        return failure.safeMessage();
    }
}
