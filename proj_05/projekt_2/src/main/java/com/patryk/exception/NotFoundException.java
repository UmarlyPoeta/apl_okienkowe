package com.patryk.exception;

/** Obiekt o podanym id nie istnieje (404). */
public class NotFoundException extends RuntimeException {

    private NotFoundException(String message) {
        super(message);
    }

    public static NotFoundException branch(Long id) {
        return new NotFoundException("Nie ma oddziału o id " + id + ".");
    }

    public static NotFoundException laptop(Long id) {
        return new NotFoundException("Nie ma laptopa o id " + id + ".");
    }
}
