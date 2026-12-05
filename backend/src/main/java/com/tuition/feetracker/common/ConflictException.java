package com.tuition.feetracker.common;

/** Thrown when a request clashes with current data or a business rule (duplicate, overpayment...). Becomes HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
