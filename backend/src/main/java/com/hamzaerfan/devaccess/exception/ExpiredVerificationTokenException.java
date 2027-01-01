package com.hamzaerfan.devaccess.exception;

public class ExpiredVerificationTokenException extends IllegalArgumentException {

    public ExpiredVerificationTokenException() {
        super("Invalid or expired verification link.");
    }
}