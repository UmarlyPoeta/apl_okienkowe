package com.patryk.io;

import java.io.IOException;

/** Plik CSV ma niepoprawną strukturę lub wartości. */
public class CsvException extends IOException {
    public CsvException(String message) {
        super(message);
    }
}
