package com.patryk.io;

import java.io.IOException;
import java.io.PushbackReader;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Zapisuje i odczytuje rekordy w formacie CSV zgodnym z RFC 4180.
 * Kolumny ustala refleksją na podstawie adnotacji {@link CsvColumn}, więc działa dla dowolnego rekordu.
 */
public final class CsvMapper<T extends Record> {

    private static final String LINE_END = "\r\n";

    private final RecordComponent[] components;
    private final Constructor<T> constructor;

    public CsvMapper(Class<T> type) {
        components = type.getRecordComponents();
        Class<?>[] types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
        try {
            constructor = type.getDeclaredConstructor(types);
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException("Brak konstruktora kanonicznego: " + type, e);
        }
    }

    public void write(Writer out, List<T> rows) throws IOException {
        List<String> cells = new ArrayList<>();
        for (RecordComponent component : components) {
            if (component.isAnnotationPresent(CsvColumn.class)) {
                cells.add(escape(header(component)));
            }
        }
        out.write(String.join(",", cells) + LINE_END);

        for (T row : rows) {
            cells.clear();
            for (RecordComponent component : components) {
                if (component.isAnnotationPresent(CsvColumn.class)) {
                    cells.add(escape(format(valueOf(component, row))));
                }
            }
            out.write(String.join(",", cells) + LINE_END);
        }
    }

    public List<T> read(Reader in) throws IOException {
        List<List<String>> lines = parse(in);
        if (lines.isEmpty()) {
            throw new CsvException("Plik CSV jest pusty.");
        }
        List<String> headers = lines.get(0);

        List<T> result = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            result.add(toRecord(headers, lines.get(i), i + 1));
        }
        return result;
    }

    private T toRecord(List<String> headers, List<String> cells, int rowNumber) throws CsvException {
        if (cells.size() != headers.size()) {
            throw new CsvException("Wiersz " + rowNumber + ": oczekiwano " + headers.size()
                    + " pól, jest " + cells.size() + ".");
        }
        Object[] arguments = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            if (!components[i].isAnnotationPresent(CsvColumn.class)) {
                continue; // pole nieeksportowane zostaje nullem
            }
            String header = header(components[i]);
            int column = headers.indexOf(header);
            if (column == -1) {
                throw new CsvException("Brak kolumny \"" + header + "\".");
            }
            String text = cells.get(column);
            try {
                arguments[i] = parseValue(text, components[i].getType());
            } catch (IllegalArgumentException e) {
                throw new CsvException("Wiersz " + rowNumber + ", kolumna \"" + header
                        + "\": niepoprawna wartość \"" + text + "\".");
            }
        }
        try {
            return constructor.newInstance(arguments);
        } catch (ReflectiveOperationException e) {
            throw new CsvException("Wiersz " + rowNumber + ": nie można utworzyć obiektu.");
        }
    }

    private static String header(RecordComponent component) {
        return component.getAnnotation(CsvColumn.class).value();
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

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object parseValue(String text, Class<?> type) {
        if (type == String.class) {
            return text.isEmpty() ? null : text;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (type == Integer.class) {
            return Integer.valueOf(trimmed);
        }
        if (type == Double.class) {
            return Double.valueOf(trimmed);
        }
        if (type.isEnum()) {
            return Enum.valueOf((Class<? extends Enum>) type, trimmed);
        }
        throw new IllegalStateException("Nieobsługiwany typ kolumny CSV: " + type);
    }

    /** Pole z przecinkiem, cudzysłowem lub końcem linii trafia w cudzysłów, a cudzysłów w środku jest podwajany. */
    private static String escape(String value) {
        boolean needsQuotes = value.chars().anyMatch(c -> c == ',' || c == '"' || c == '\n' || c == '\r');
        return needsQuotes ? '"' + value.replace("\"", "\"\"") + '"' : value;
    }

    private static List<List<String>> parse(Reader source) throws IOException {
        PushbackReader in = new PushbackReader(source, 1);
        int first = in.read();
        if (first != -1 && first != '\uFEFF') { // pomijamy BOM dopisywany m.in. przez Excela
            in.unread(first);
        }

        List<List<String>> lines = new ArrayList<>();
        List<String> line = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;

        int c;
        while ((c = in.read()) != -1) {
            if (quoted) {
                if (c != '"') {
                    cell.append((char) c);
                } else {
                    int next = in.read();
                    if (next == '"') {
                        cell.append('"');
                    } else {
                        quoted = false;
                        if (next != -1) {
                            in.unread(next);
                        }
                    }
                }
            } else if (c == '"' && cell.isEmpty()) {
                quoted = true;
            } else if (c == ',') {
                line.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                line.add(cell.toString());
                cell.setLength(0);
                addLine(lines, line);
                line = new ArrayList<>();
            } else {
                cell.append((char) c);
            }
        }
        if (quoted) {
            throw new CsvException("Niezamknięty cudzysłów w pliku CSV.");
        }
        line.add(cell.toString());
        addLine(lines, line);
        return lines;
    }

    /** Pomija puste linie, w tym te powstałe z pary CR LF. */
    private static void addLine(List<List<String>> lines, List<String> line) {
        if (line.size() > 1 || !line.get(0).isBlank()) {
            lines.add(line);
        }
    }
}
