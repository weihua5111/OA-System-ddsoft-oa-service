package org.flowengine.infrastructure.im.exception;

public class ImIdempotentException extends RuntimeException {

    private final String idempotentKey;

    public ImIdempotentException(String message) {
        super(message);
        this.idempotentKey = null;
    }

    public ImIdempotentException(String message, String idempotentKey) {
        super(message);
        this.idempotentKey = idempotentKey;
    }

    public String getIdempotentKey() {
        return idempotentKey;
    }
}
