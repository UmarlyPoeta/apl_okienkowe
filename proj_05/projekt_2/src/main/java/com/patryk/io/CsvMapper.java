package com.patryk.io;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Zamienia rekordy na tekst CSV zgodny z RFC 4180.
 * Kolumny ustala refleksją na podstawie adnotacji {@link CsvColumn}, więc działa dla dowolnego rekordu.
 */
public final class CsvMapper<T extends Record> {

    private static final String LINE_END = "\r\n";

    private final List<RecordComponent> columns;

    public CsvMapper(Class<T> type) {
        columns = Arrays.stream(type.getRecordComponents())
                .filter(c -> c.isAnnotationPresent(CsvColumn.class))
                .toList();
    }

    public String write(List<T> rows) {
        StringBuilder out = new StringBuilder();
        out.append(columns.stream()
                .map(c -> escape(c.getAnnotation(CsvColumn.class).value()))
                .collect(Collectors.joining(","))).append(LINE_END);
        for (T row : rows) {
            out.append(columns.stream()
                    .map(c -> escape(format(valueOf(c, row))))
                    .collect(Collectors.joining(","))).append(LINE_END);
        }
        return out.toString();
    }

    private static Object valueOf(RecordComponent component, Object row) {
        try {
            return component.getAccessor().invoke(row);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Nie można odczytać pola " + component.getName(), e);
        }
    }

    private static String format(Object value) {
        if (value == null) {
            return "";
        }
        return value instanceof Enum<?> e ? e.name() : value.toString();
    }

    /** Pole z przecinkiem, cudzysłowem lub końcem linii trafia w cudzysłów, a cudzysłów w środku jest podwajany. */
    private static String escape(String value) {
        boolean needsQuotes = value.chars().anyMatch(c -> c == ',' || c == '"' || c == '\n' || c == '\r');
        return needsQuotes ? '"' + value.replace("\"", "\"\"") + '"' : value;
    }
}
