package com.patryk;

import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StoreFacade {

    public record BranchRow(
            String name,
            int currentLoad,
            int capacity,
            double totalValue
    ) {
        public double fillPercent() {
            return capacity == 0 ? 0 : currentLoad * 100.0 / capacity;
        }
    }

    public record LaptopRow(
            int id,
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

    public static class StoreException extends Exception {
        public StoreException(String message) {
            super(message);
        }
    }

    public static final int MIN_YEAR = 1990;

    private final StorageManager manager = new StorageManager();
    private final Map<Integer, Laptop> laptopsById = new LinkedHashMap<>();
    private final Map<Laptop, Integer> idsByLaptop = new IdentityHashMap<>();
    private int nextId = 1;

    public StoreFacade() {
        this(true);
    }

    public StoreFacade(boolean sampleData) {
        if (sampleData) {
            loadSampleData();
        }
    }

    public List<BranchRow> getBranches() {
        return sortedBranches().stream()
                .map(b -> new BranchRow(
                        b.getBranchName(),
                        b.getLaptopList().size(),
                        b.getMaxCapacity(),
                        b.totalValue()))
                .toList();
    }

    public List<String> getBranchNames() {
        return sortedBranches().stream().map(Branch::getBranchName).toList();
    }

    public List<LaptopRow> getLaptops(String branchName) {
        return getLaptops(branchName, "", null);
    }

    public List<LaptopRow> getLaptops(String branchName, String fragment, LaptopCondition condition) {
        String needle = fragment == null ? "" : fragment.trim().toLowerCase(Locale.ROOT);
        List<LaptopRow> result = new ArrayList<>();

        for (Branch branch : sortedBranches()) {
            if (branchName != null && !branch.getBranchName().equals(branchName)) {
                continue;
            }
            for (Laptop laptop : branch.getLaptopList()) {
                boolean matchesText = needle.isEmpty()
                        || laptop.getModel().toLowerCase(Locale.ROOT).contains(needle)
                        || laptop.getBrand().toLowerCase(Locale.ROOT).contains(needle);
                boolean matchesCondition = condition == null || laptop.getCondition() == condition;
                if (matchesText && matchesCondition) {
                    result.add(toRow(branch, laptop));
                }
            }
        }
        return result;
    }

    public List<LaptopRow> getAvailableLaptops(String branchName, String fragment) {
        return getLaptops(branchName, fragment, LaptopCondition.WORKING);
    }

    public double getTotalValue() {
        return manager.getBranches().stream().mapToDouble(Branch::totalValue).sum();
    }

    public int getLaptopCount() {
        return manager.getBranches().stream().mapToInt(b -> b.getLaptopList().size()).sum();
    }

    public void addBranch(String name, int capacity) throws StoreException {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new StoreException("Nazwa oddziału nie może być pusta.");
        }
        if (capacity <= 0) {
            throw new StoreException("Pojemność oddziału musi być większa od zera.");
        }
        if (manager.getBranch(trimmed) != null) {
            throw new StoreException("Oddział \"" + trimmed + "\" już istnieje.");
        }
        manager.addBranch(trimmed, capacity);
    }

    public void removeBranch(String name) throws StoreException {
        Branch branch = requireBranch(name);
        if (!branch.getLaptopList().isEmpty()) {
            throw new StoreException("Oddział \"" + name + "\" nie jest pusty. Najpierw przenieś lub usuń jego laptopy.");
        }
        manager.removeBranch(name);
    }

    public void addLaptop(String branchName, LaptopForm form) throws StoreException {
        Branch branch = requireBranch(branchName);
        validate(form);

        if (branch.getLaptopList().size() >= branch.getMaxCapacity()) {
            throw new StoreException("Oddział \"" + branchName + "\" jest pełny.");
        }

        Laptop laptop = new Laptop(
                form.model().trim(),
                form.brand().trim(),
                form.condition(),
                form.year(),
                form.price(),
                form.ramGb(),
                form.batteryHealth());

        if (containsDuplicate(branch, laptop, null)) {
            throw new StoreException("W oddziale \"" + branchName + "\" jest już laptop "
                    + laptop.getBrand() + " " + laptop.getModel() + " z roku " + laptop.getYear() + ".");
        }

        branch.addLaptop(laptop);
        idFor(laptop);
    }

    public void updateLaptop(int id, LaptopCondition condition, int year, double price) throws StoreException {
        Laptop laptop = requireLaptop(id);
        Branch branch = branchOf(laptop);
        validateCondition(condition);
        validateYear(year);
        validatePrice(price);

        Laptop probe = new Laptop(laptop.getModel(), laptop.getBrand(), condition, year, price);
        if (containsDuplicate(branch, probe, laptop)) {
            throw new StoreException("W oddziale jest już ten model z roku " + year + ".");
        }

        branch.changeCondition(laptop, condition);
        branch.changeYear(laptop, year);
        laptop.setPrice(price);
    }

    public void removeLaptop(int id) throws StoreException {
        Laptop laptop = requireLaptop(id);
        branchOf(laptop).removeLaptop(laptop);
        forget(laptop);
    }

    public void sellLaptop(int id) throws StoreException {
        Laptop laptop = requireLaptop(id);
        if (laptop.getCondition() != LaptopCondition.WORKING) {
            throw new StoreException("Można kupić tylko sprawny laptop.");
        }
        branchOf(laptop).sellLaptop(laptop);
        forget(laptop);
    }

    public void transferLaptop(int id, String targetBranchName) throws StoreException {
        Laptop laptop = requireLaptop(id);
        Branch from = branchOf(laptop);
        Branch to = requireBranch(targetBranchName);

        if (from == to) {
            throw new StoreException("Laptop już jest w oddziale \"" + targetBranchName + "\".");
        }
        if (to.getLaptopList().size() >= to.getMaxCapacity()) {
            throw new StoreException("Oddział \"" + targetBranchName + "\" jest pełny.");
        }
        if (containsDuplicate(to, laptop, null)) {
            throw new StoreException("W oddziale \"" + targetBranchName + "\" jest już taki laptop.");
        }

        manager.transferLaptop(laptop, from.getBranchName(), to.getBranchName());
    }

    private List<Branch> sortedBranches() {
        return manager.getBranches().stream()
                .sorted(Comparator.comparing(Branch::getBranchName))
                .toList();
    }

    private LaptopRow toRow(Branch branch, Laptop laptop) {
        return new LaptopRow(
                idFor(laptop),
                branch.getBranchName(),
                laptop.getModel(),
                laptop.getBrand(),
                laptop.getCondition(),
                laptop.getYear(),
                laptop.getPrice(),
                laptop.getRamGb(),
                laptop.getBatteryHealth());
    }

    private int idFor(Laptop laptop) {
        return idsByLaptop.computeIfAbsent(laptop, l -> {
            int id = nextId++;
            laptopsById.put(id, l);
            return id;
        });
    }

    private void forget(Laptop laptop) {
        Integer id = idsByLaptop.remove(laptop);
        if (id != null) {
            laptopsById.remove(id);
        }
    }

    private Branch requireBranch(String name) throws StoreException {
        Branch branch = name == null ? null : manager.getBranch(name);
        if (branch == null) {
            throw new StoreException("Nie ma oddziału \"" + name + "\".");
        }
        return branch;
    }

    private Laptop requireLaptop(int id) throws StoreException {
        Laptop laptop = laptopsById.get(id);
        if (laptop == null) {
            throw new StoreException("Nie znaleziono laptopa o ID " + id + ".");
        }
        return laptop;
    }

    private Branch branchOf(Laptop laptop) throws StoreException {
        for (Branch branch : manager.getBranches()) {
            if (branch.getLaptopList().contains(laptop)) {
                return branch;
            }
        }
        throw new StoreException("Laptop nie należy do żadnego oddziału.");
    }

    private boolean containsDuplicate(Branch branch, Laptop candidate, Laptop ignored) {
        for (Laptop other : branch.getLaptopList()) {
            if (other != ignored && other.compareTo(candidate) == 0) {
                return true;
            }
        }
        return false;
    }

    private void validate(LaptopForm form) throws StoreException {
        if (form == null) {
            throw new StoreException("Brak danych laptopa.");
        }
        if (form.model() == null || form.model().isBlank()) {
            throw new StoreException("Model nie może być pusty.");
        }
        if (form.brand() == null || form.brand().isBlank()) {
            throw new StoreException("Marka nie może być pusta.");
        }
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

    private void validateCondition(LaptopCondition condition) throws StoreException {
        if (condition == null) {
            throw new StoreException("Wybierz stan laptopa.");
        }
    }

    private void validateYear(int year) throws StoreException {
        int current = Year.now().getValue();
        if (year < MIN_YEAR || year > current) {
            throw new StoreException("Rok musi być w zakresie " + MIN_YEAR + "–" + current + ".");
        }
    }

    private void validatePrice(double price) throws StoreException {
        if (price < 0 || Double.isNaN(price) || Double.isInfinite(price)) {
            throw new StoreException("Cena nie może być ujemna.");
        }
    }

    private void loadSampleData() {
        try {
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
        } catch (StoreException e) {
            throw new IllegalStateException("Niepoprawne dane przykładowe: " + e.getMessage(), e);
        }
    }
}
