package com.patryk;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.exception.ConstraintViolationException;

import com.patryk.dao.BranchDao;
import com.patryk.dao.LaptopDao;
import com.patryk.dao.RatingDao;
import com.patryk.io.BinaryStorage;
import com.patryk.io.BranchCsvRow;
import com.patryk.io.CsvMapper;

import jakarta.persistence.PersistenceException;

/**
 * Kontroler między UI a bazą danych: sprawdza reguły biznesowe i wyznacza granice transakcji.
 * Zapytania są w klasach DAO, a UI dostaje rekordy zamiast encji.
 */
public class StoreFacade {

    /** Dane oddziału dla UI; averageRating jest nullem, gdy oddział nie ma ocen. */
    public record BranchRow(
            String name,
            long currentLoad,
            int capacity,
            double totalValue,
            long ratingCount,
            Double averageRating
    ) {
        public double fillPercent() {
            return capacity == 0 ? 0 : currentLoad * 100.0 / capacity;
        }
    }

    public record LaptopRow(
            long id,
            String branch,
            String model,
            String brand,
            LaptopCondition condition,
            int year,
            double price,
            int ramGb,
            int batteryHealth
    ) {}

    public record LaptopForm(
            String model,
            String brand,
            LaptopCondition condition,
            int year,
            double price,
            int ramGb,
            int batteryHealth
    ) {}

    public record RatingRow(LocalDate date, int score, String comment) {}

    /** Statystyki laptopów z zapytań grupujących (Criteria API). */
    public record LaptopStats(Map<LaptopCondition, Long> byCondition, List<LaptopDao.BrandStat> byBrand) {}

    public static class StoreException extends Exception {
        public StoreException(String message) {
            super(message);
        }

        public StoreException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    @FunctionalInterface
    private interface Work<T> {
        T run(Session session) throws StoreException;
    }

    @FunctionalInterface
    private interface Action {
        void run(Session session) throws StoreException;
    }

    public static final int MIN_YEAR = 1990;

    private final SessionFactory sessionFactory;

    public StoreFacade(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    // ---------- odczyt ----------

    public List<BranchRow> getBranches() throws StoreException {
        return query(session -> new BranchDao(session).findSummaries().stream()
                .map(b -> new BranchRow(b.name(), b.laptopCount(), b.capacity(), b.totalValue(),
                        b.ratingCount(), b.averageRating()))
                .toList());
    }

    public List<String> getBranchNames() throws StoreException {
        return query(session -> new BranchDao(session).findNames());
    }

    public List<LaptopRow> getLaptops(String branchName) throws StoreException {
        return getLaptops(branchName, "", null);
    }

    public List<LaptopRow> getLaptops(String branchName, String fragment, LaptopCondition condition)
            throws StoreException {
        return query(session -> new LaptopDao(session).search(branchName, fragment, condition).stream()
                .map(StoreFacade::toRow)
                .toList());
    }

    public List<LaptopRow> getAvailableLaptops(String branchName, String fragment) throws StoreException {
        return getLaptops(branchName, fragment, LaptopCondition.WORKING);
    }

    /** @param branchName nazwa oddziału albo null dla wszystkich */
    public LaptopStats getLaptopStats(String branchName) throws StoreException {
        return query(session -> {
            LaptopDao laptops = new LaptopDao(session);
            return new LaptopStats(laptops.countByCondition(branchName), laptops.statsByBrand(branchName));
        });
    }

    public List<RatingRow> getRatings(String branchName) throws StoreException {
        return query(session -> new RatingDao(session).findByBranch(branchName).stream()
                .map(r -> new RatingRow(r.getRatedOn(), r.getScore(), r.getComment()))
                .toList());
    }

    // ---------- modyfikacje ----------

    public void addBranch(String name, int capacity) throws StoreException {
        execute(session -> {
            BranchDao branches = new BranchDao(session);
            Branch branch = newBranch(name, capacity);
            if (branches.findByName(branch.getBranchName()).isPresent()) {
                throw new StoreException("Oddział \"" + branch.getBranchName() + "\" już istnieje.");
            }
            branches.save(branch);
        });
    }

    public void removeBranch(String name) throws StoreException {
        execute(session -> {
            Branch branch = requireBranch(session, name);
            if (new LaptopDao(session).countInBranch(branch) > 0) {
                throw new StoreException("Oddział \"" + name
                        + "\" nie jest pusty. Najpierw przenieś lub usuń jego laptopy.");
            }
            new BranchDao(session).delete(branch);
        });
    }

    public void addLaptop(String branchName, LaptopForm form) throws StoreException {
        validate(form);
        execute(session -> {
            Branch branch = requireBranch(session, branchName);
            Laptop laptop = newLaptop(form);
            requireRoomFor(session, branch, laptop);
            laptop.setBranch(branch);
            new LaptopDao(session).save(laptop);
        });
    }

    public void updateLaptop(long id, LaptopCondition condition, int year, double price) throws StoreException {
        validateCondition(condition);
        validateYear(year);
        validatePrice(price);
        execute(session -> {
            Laptop laptop = requireLaptop(session, id);
            if (new LaptopDao(session).existsInBranch(
                    laptop.getBranch(), laptop.getModel(), laptop.getBrand(), year, id)) {
                throw new StoreException("W oddziale jest już ten model z roku " + year + ".");
            }
            // encja jest zarządzana przez sesję: UPDATE wykona się sam przy commicie (dirty checking)
            laptop.setCondition(condition);
            laptop.setYear(year);
            laptop.setPrice(price);
        });
    }

    public void removeLaptop(long id) throws StoreException {
        execute(session -> new LaptopDao(session).delete(requireLaptop(session, id)));
    }

    public void sellLaptop(long id) throws StoreException {
        execute(session -> {
            Laptop laptop = requireLaptop(session, id);
            if (laptop.getCondition() != LaptopCondition.WORKING) {
                throw new StoreException("Można kupić tylko sprawny laptop.");
            }
            new LaptopDao(session).delete(laptop);
        });
    }

    public void transferLaptop(long id, String targetBranchName) throws StoreException {
        execute(session -> {
            Laptop laptop = requireLaptop(session, id);
            Branch target = requireBranch(session, targetBranchName);
            if (laptop.getBranch().getId().equals(target.getId())) {
                throw new StoreException("Laptop już jest w oddziale \"" + targetBranchName + "\".");
            }
            requireRoomFor(session, target, laptop);
            // Zmieniamy tylko stronę właścicielską. Usunięcie z listy starego oddziału
            // przez orphanRemoval skasowałoby laptop z bazy.
            laptop.setBranch(target);
        });
    }

    public void addRating(String branchName, int score, String comment) throws StoreException {
        if (score < Rating.MIN_SCORE || score > Rating.MAX_SCORE) {
            throw new StoreException("Ocena musi być w zakresie "
                    + Rating.MIN_SCORE + "–" + Rating.MAX_SCORE + ".");
        }
        validateLength("Komentarz", comment, Rating.MAX_COMMENT_LENGTH);
        execute(session -> {
            Rating rating = new Rating(score, LocalDate.now(), comment);
            rating.setBranch(requireBranch(session, branchName));
            new RatingDao(session).save(rating);
        });
    }

    // ---------- pliki ----------

    /** Zapisuje wszystkie oddziały z laptopami i ocenami do pliku binarnego. */
    public void saveState(Path file) throws StoreException {
        execute(session -> {
            // zapis wewnątrz sesji, bo listy ładują się leniwie dopiero podczas serializacji
            try {
                BinaryStorage.save(file, new BranchDao(session).findAll());
            } catch (IOException e) {
                throw new StoreException("Nie udało się zapisać pliku: " + e.getMessage(), e);
            }
        });
    }

    /** Zastępuje całą zawartość bazy stanem z pliku binarnego. */
    public void loadState(Path file) throws StoreException {
        List<Branch> saved;
        try {
            saved = BinaryStorage.load(file);
        } catch (IOException e) {
            throw new StoreException("Nie udało się odczytać pliku: " + e.getMessage(), e);
        }
        execute(session -> {
            BranchDao branches = new BranchDao(session);
            branches.findAll().forEach(branches::delete);
            session.flush(); // DELETE musi trafić do bazy przed INSERT-ami, inaczej zadziała UNIQUE na nazwie

            for (Branch old : saved) {
                // nowe obiekty, bo odczytane mają już ID i dla persist() byłyby encjami "detached"
                Branch branch = newBranch(old.getBranchName(), old.getMaxCapacity());
                fillWithLaptops(branch, old.getLaptopList().stream().map(StoreFacade::toForm).toList());
                for (Rating r : old.getRatings()) {
                    branch.addRating(new Rating(r.getScore(), r.getRatedOn(), r.getComment()));
                }
                branches.save(branch);
            }
        });
    }

    /** Eksportuje oddział i jego laptopy; dane pochodzą z zapytania HQL. */
    public void exportCsv(String branchName, Path file) throws StoreException {
        List<BranchCsvRow> rows = query(session -> new BranchDao(session).findCsvRows(branchName));
        if (rows.isEmpty()) {
            throw noSuchBranch(branchName);
        }
        try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            new CsvMapper<>(BranchCsvRow.class).write(out, rows);
        } catch (IOException e) {
            throw new StoreException("Nie udało się zapisać pliku: " + e.getMessage(), e);
        }
    }

    /**
     * Importuje oddział z CSV. Istniejącemu zastępuje pojemność i laptopy (oceny zostają),
     * a nieistniejący tworzy.
     *
     * @return nazwa zaimportowanego oddziału
     */
    public String importCsv(Path file) throws StoreException {
        List<BranchCsvRow> rows;
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            rows = new CsvMapper<>(BranchCsvRow.class).read(in);
        } catch (IOException e) {
            throw new StoreException("Nie udało się odczytać pliku: " + e.getMessage(), e);
        }
        if (rows.isEmpty()) {
            throw new StoreException("Plik CSV nie zawiera danych oddziału.");
        }

        BranchCsvRow first = rows.get(0);
        for (BranchCsvRow row : rows) {
            if (row.branch() == null || row.capacity() == null
                    || !row.branch().equals(first.branch()) || !row.capacity().equals(first.capacity())) {
                throw new StoreException("Każdy wiersz pliku musi mieć tę samą nazwę i pojemność oddziału.");
            }
            if (row.hasLaptop() && !row.isLaptopComplete()) {
                throw new StoreException("Plik zawiera laptop z brakującymi danymi.");
            }
        }
        List<LaptopForm> laptops = rows.stream()
                .filter(BranchCsvRow::hasLaptop)
                .map(r -> new LaptopForm(r.model(), r.brand(), r.condition(), r.year(), r.price(),
                        r.ramGb(), r.batteryHealth()))
                .toList();

        return query(session -> {
            BranchDao branches = new BranchDao(session);
            Branch imported = newBranch(first.branch(), first.capacity());
            Branch branch = branches.findByName(imported.getBranchName()).orElse(null);
            if (branch == null) {
                branch = imported;
                branches.save(branch);
            } else {
                branch.setMaxCapacity(imported.getMaxCapacity());
                branch.getLaptopList().clear(); // orphanRemoval usuwa laptopy z bazy
                session.flush();
            }
            fillWithLaptops(branch, laptops); // kaskada zapisze nowe laptopy przy commicie
            return branch.getBranchName();
        });
    }

    // ---------- transakcje ----------

    /** Wykonuje pracę w jednej transakcji: commit po sukcesie, rollback po wyjątku. */
    private <T> T query(Work<T> work) throws StoreException {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = session.beginTransaction();
            try {
                T result = work.run(session);
                transaction.commit();
                return result;
            } catch (StoreException | RuntimeException e) {
                if (transaction.getStatus().canRollback()) {
                    transaction.rollback();
                }
                throw e;
            }
        } catch (ConstraintViolationException e) {
            throw new StoreException("Dane naruszają ograniczenia bazy danych.", e);
        } catch (PersistenceException e) { // nadklasa HibernateException
            throw new StoreException("Błąd bazy danych: " + e.getMessage(), e);
        }
    }

    private void execute(Action action) throws StoreException {
        query(session -> {
            action.run(session);
            return null;
        });
    }

    // ---------- pomocnicze ----------

    private static LaptopRow toRow(Laptop laptop) {
        return new LaptopRow(
                laptop.getId(),
                laptop.getBranch().getBranchName(),
                laptop.getModel(),
                laptop.getBrand(),
                laptop.getCondition(),
                laptop.getYear(),
                laptop.getPrice(),
                laptop.getRamGb(),
                laptop.getBatteryHealth());
    }

    private static LaptopForm toForm(Laptop laptop) {
        return new LaptopForm(laptop.getModel(), laptop.getBrand(), laptop.getCondition(), laptop.getYear(),
                laptop.getPrice(), laptop.getRamGb(), laptop.getBatteryHealth());
    }

    private static Laptop newLaptop(LaptopForm form) {
        return new Laptop(form.model().trim(), form.brand().trim(), form.condition(), form.year(),
                form.price(), form.ramGb(), form.batteryHealth());
    }

    private static Branch newBranch(String name, int capacity) throws StoreException {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new StoreException("Nazwa oddziału nie może być pusta.");
        }
        validateLength("Nazwa oddziału", trimmed, Branch.MAX_NAME_LENGTH);
        if (capacity <= 0) {
            throw new StoreException("Pojemność oddziału musi być większa od zera.");
        }
        return new Branch(trimmed, capacity);
    }

    /** Wypełnia pusty oddział laptopami z pliku, pilnując tych samych reguł co ręczne dodawanie. */
    private static void fillWithLaptops(Branch branch, List<LaptopForm> forms) throws StoreException {
        if (forms.size() > branch.getMaxCapacity()) {
            throw new StoreException("Laptopy z pliku nie mieszczą się w oddziale \""
                    + branch.getBranchName() + "\".");
        }
        TreeSet<Laptop> unique = new TreeSet<>(); // porównuje przez Laptop.compareTo
        for (LaptopForm form : forms) {
            validate(form);
            Laptop laptop = newLaptop(form);
            if (!unique.add(laptop)) {
                throw duplicate(branch, laptop);
            }
            branch.addLaptop(laptop);
        }
    }

    private static void requireRoomFor(Session session, Branch branch, Laptop laptop) throws StoreException {
        LaptopDao laptops = new LaptopDao(session);
        if (laptops.countInBranch(branch) >= branch.getMaxCapacity()) {
            throw new StoreException("Oddział \"" + branch.getBranchName() + "\" jest pełny.");
        }
        if (laptops.existsInBranch(branch, laptop.getModel(), laptop.getBrand(), laptop.getYear(), null)) {
            throw duplicate(branch, laptop);
        }
    }

    private static Branch requireBranch(Session session, String name) throws StoreException {
        return new BranchDao(session).findByName(name).orElseThrow(() -> noSuchBranch(name));
    }

    private static Laptop requireLaptop(Session session, long id) throws StoreException {
        return new LaptopDao(session).findById(id)
                .orElseThrow(() -> new StoreException("Nie znaleziono laptopa o ID " + id + "."));
    }

    private static StoreException noSuchBranch(String name) {
        return new StoreException("Nie ma oddziału \"" + name + "\".");
    }

    private static StoreException duplicate(Branch branch, Laptop laptop) {
        return new StoreException("W oddziale \"" + branch.getBranchName() + "\" jest już laptop "
                + laptop.getBrand() + " " + laptop.getModel() + " z roku " + laptop.getYear() + ".");
    }

    private static void validateLength(String field, String value, int max) throws StoreException {
        if (value != null && value.trim().length() > max) {
            throw new StoreException(field + ": najwyżej " + max + " znaków.");
        }
    }

    private static void validate(LaptopForm form) throws StoreException {
        if (form == null) {
            throw new StoreException("Brak danych laptopa.");
        }
        if (form.model() == null || form.model().isBlank()) {
            throw new StoreException("Model nie może być pusty.");
        }
        if (form.brand() == null || form.brand().isBlank()) {
            throw new StoreException("Marka nie może być pusta.");
        }
        validateLength("Model", form.model(), Laptop.MAX_TEXT_LENGTH);
        validateLength("Marka", form.brand(), Laptop.MAX_TEXT_LENGTH);
        validateCondition(form.condition());
        validateYear(form.year());
        validatePrice(form.price());
        if (form.ramGb() <= 0) {
            throw new StoreException("Ilość RAM musi być większa od zera.");
        }
        if (form.batteryHealth() < 0 || form.batteryHealth() > 100) {
            throw new StoreException("Stan baterii musi być w zakresie 0–100%.");
        }
    }

    private static void validateCondition(LaptopCondition condition) throws StoreException {
        if (condition == null) {
            throw new StoreException("Wybierz stan laptopa.");
        }
    }

    private static void validateYear(int year) throws StoreException {
        int current = Year.now().getValue();
        if (year < MIN_YEAR || year > current) {
            throw new StoreException("Rok musi być w zakresie " + MIN_YEAR + "–" + current + ".");
        }
    }

    private static void validatePrice(double price) throws StoreException {
        if (price < 0 || Double.isNaN(price) || Double.isInfinite(price)) {
            throw new StoreException("Cena nie może być ujemna.");
        }
    }

    /** Wypełnia bazę przykładowymi danymi, jeżeli nie ma w niej żadnego oddziału. */
    public void loadSampleDataIfEmpty() throws StoreException {
        if (!getBranchNames().isEmpty()) {
            return;
        }
        addBranch("Kraków", 10);
        addBranch("Warszawa", 15);
        addBranch("Wrocław", 12);
        addBranch("Gdańsk", 4);

        addLaptop("Kraków", new LaptopForm("ThinkPad T480", "Lenovo", LaptopCondition.WORKING, 2018, 1199.0, 16, 87));
        addLaptop("Kraków", new LaptopForm("Latitude 7490", "Dell", LaptopCondition.IN_TESTING, 2018, 999.0, 8, 100));
        addLaptop("Kraków", new LaptopForm("MacBook Pro 13", "Apple", LaptopCondition.WORKING, 2020, 3499.0, 16, 92));
        addLaptop("Kraków", new LaptopForm("EliteBook 840 G5", "HP", LaptopCondition.DAMAGED, 2019, 649.0, 8, 61));
        addLaptop("Warszawa", new LaptopForm("ThinkPad T14", "Lenovo", LaptopCondition.WORKING, 2021, 2199.0, 16, 95));
        addLaptop("Warszawa", new LaptopForm("XPS 13", "Dell", LaptopCondition.IN_REPAIR, 2020, 2799.0, 16, 78));
        addLaptop("Warszawa", new LaptopForm("ZenBook 14", "Asus", LaptopCondition.WORKING, 2019, 899.0, 8, 83));
        addLaptop("Gdańsk", new LaptopForm("Pavilion 15", "HP", LaptopCondition.WORKING, 2020, 1399.0, 8, 90));
        addLaptop("Gdańsk", new LaptopForm("ThinkPad X1 Carbon", "Lenovo", LaptopCondition.WORKING, 2017, 1499.0, 16, 70));

        addRating("Kraków", 5, "Szybka obsługa, polecam");
        addRating("Kraków", 4, "");
        addRating("Warszawa", 3, "Długa kolejka");
    }
}
