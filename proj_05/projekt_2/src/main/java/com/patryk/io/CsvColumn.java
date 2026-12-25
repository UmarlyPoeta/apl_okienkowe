package com.patryk.io;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Oznacza składową rekordu zapisywaną do CSV; wartość to nagłówek kolumny.
 * RUNTIME jest konieczne, bo adnotację odczytuje refleksją {@link CsvMapper}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.RECORD_COMPONENT)
public @interface CsvColumn {
    String value();
}
