package com.patryk.io;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.patryk.Branch;

/** Zapis i odczyt oddziałów (z laptopami i ocenami) przez serializację. Niezależne od UI i bazy. */
public final class BinaryStorage {

    // Deserializacja obcego pliku może utworzyć dowolny obiekt z classpath, dlatego dopuszczamy tylko potrzebne klasy.
    private static final ObjectInputFilter FILTER =
            ObjectInputFilter.Config.createFilter("com.patryk.*;java.lang.*;java.util.*;java.time.*;!*");

    private BinaryStorage() {
    }

    public static void save(Path file, List<Branch> branches) throws IOException {
        try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
            out.writeObject(new ArrayList<>(branches));
        }
    }

    public static List<Branch> load(Path file) throws IOException {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            in.setObjectInputFilter(FILTER);
            List<Branch> branches = new ArrayList<>();
            for (Object item : (List<?>) in.readObject()) {
                branches.add((Branch) item);
            }
            return branches;
        } catch (ClassNotFoundException | ClassCastException e) {
            throw new IOException("Plik nie zawiera zapisanego stanu oddziałów.", e);
        }
    }
}
