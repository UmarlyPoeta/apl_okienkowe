package com.patryk.exception;

/** Poprawne żądanie kłóci się z aktualnym stanem danych, np. oddział jest pełny (409). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
