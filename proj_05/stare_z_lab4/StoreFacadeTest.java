package com.patryk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import org.hibernate.SessionFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.patryk.dao.HibernateUtil;
import com.patryk.dao.LaptopDao;

public class StoreFacadeTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private SessionFactory sessionFactory;
    private StoreFacade facade;

    @Before
    public void setUp() throws Exception {
        Properties inMemory = new Properties();
        inMemory.setProperty("hibernate.connection.url", "jdbc:h2:mem:" + UUID.randomUUID());
        inMemory.setProperty("hibernate.hbm2ddl.auto", "create-drop");
        sessionFactory = HibernateUtil.createSessionFactory(inMemory);
        facade = new StoreFacade(sessionFactory);
        facade.addBranch("Kraków", 2);
        facade.addBranch("Gdańsk", 1);
        facade.addLaptop("Kraków", form("T480", "Lenovo", LaptopCondition.WORKING, 2018, 1200));
    }

    @After
    public void tearDown() {
        sessionFactory.close();
    }

    private static StoreFacade.LaptopForm form(String model, String brand, LaptopCondition c, int year, double price) {
        return new StoreFacade.LaptopForm(model, brand, c, year, price, 8, 100);
    }

    private long idOf(String model) throws StoreFacade.StoreException {
        return facade.getLaptops(null).stream().filter(l -> l.model().equals(model)).findFirst().orElseThrow().id();
    }

    private static void expectError(ThrowingRunnable action) {
        try {
            action.run();
            fail("Oczekiwano StoreException");
        } catch (StoreFacade.StoreException expected) {
        }
    }

    private interface ThrowingRunnable {
        void run() throws StoreFacade.StoreException;
    }

    @Test
    public void branchesAreSortedAndCountLaptops() throws Exception {
        List<StoreFacade.BranchRow> rows = facade.getBranches();
        assertEquals("Gdańsk", rows.get(0).name());
        assertEquals(1, rows.get(1).currentLoad());
        assertEquals(50.0, rows.get(1).fillPercent(), 0.001);
        assertEquals(1200.0, rows.get(1).totalValue(), 0.001);
    }

    @Test
    public void addBranchValidates() {
        expectError(() -> facade.addBranch("  ", 5));
        expectError(() -> facade.addBranch("Kraków", 5));
        expectError(() -> facade.addBranch("Łódź", 0));
    }

    @Test
    public void addLaptopRejectsDuplicateFullBranchAndBadData() throws Exception {
        expectError(() -> facade.addLaptop("Kraków", form("T480", "Lenovo", LaptopCondition.DAMAGED, 2018, 100)));
        expectError(() -> facade.addLaptop("Kraków", form("", "Lenovo", LaptopCondition.WORKING, 2018, 100)));
        expectError(() -> facade.addLaptop("Kraków", form("X", "Y", LaptopCondition.WORKING, 1980, 100)));
        expectError(() -> facade.addLaptop("Kraków", form("X", "Y", LaptopCondition.WORKING, 2018, -1)));
        expectError(() -> facade.addLaptop("Nigdzie", form("X", "Y", LaptopCondition.WORKING, 2018, 1)));
        facade.addLaptop("Kraków", form("X1", "Lenovo", LaptopCondition.WORKING, 2019, 2000));
        expectError(() -> facade.addLaptop("Kraków", form("X2", "Lenovo", LaptopCondition.WORKING, 2019, 2000)));
    }

    @Test
    public void filteringByTextAndCondition() throws Exception {
        facade.addLaptop("Kraków", form("XPS", "Dell", LaptopCondition.DAMAGED, 2020, 900));
        assertEquals(1, facade.getLaptops(null, "dell", null).size());
        assertEquals(1, facade.getLaptops("Kraków", "", LaptopCondition.DAMAGED).size());
        assertEquals(0, facade.getLaptops("Gdańsk", "", null).size());
        assertEquals(1, facade.getAvailableLaptops(null, "").size());
    }

    @Test
    public void updateChangesConditionYearPrice() throws Exception {
        long id = idOf("T480");
        facade.updateLaptop(id, LaptopCondition.IN_REPAIR, 2019, 999);
        StoreFacade.LaptopRow row = facade.getLaptops("Kraków").get(0);
        assertEquals(LaptopCondition.IN_REPAIR, row.condition());
        assertEquals(2019, row.year());
        assertEquals(999.0, row.price(), 0.001);
        assertEquals(id, row.id());
    }

    @Test
    public void transferMovesLaptopAndRespectsCapacity() throws Exception {
        long id = idOf("T480");
        expectError(() -> facade.transferLaptop(id, "Kraków"));
        facade.transferLaptop(id, "Gdańsk");
        assertEquals(1, facade.getLaptops("Gdańsk").size());
        assertEquals(0, facade.getLaptops("Kraków").size());
        assertEquals(id, facade.getLaptops("Gdańsk").get(0).id());

        facade.addLaptop("Kraków", form("XPS", "Dell", LaptopCondition.WORKING, 2020, 900));
        expectError(() -> facade.transferLaptop(idOf("XPS"), "Gdańsk"));
    }

    @Test
    public void sellOnlyWorkingAndRemoveBranchOnlyWhenEmpty() throws Exception {
        facade.addLaptop("Kraków", form("XPS", "Dell", LaptopCondition.DAMAGED, 2020, 900));
        expectError(() -> facade.sellLaptop(idOf("XPS")));
        expectError(() -> facade.removeBranch("Kraków"));

        long id = idOf("T480");
        facade.sellLaptop(id);
        expectError(() -> facade.sellLaptop(id));
        facade.removeLaptop(idOf("XPS"));
        facade.removeBranch("Kraków");
        assertFalse(facade.getBranchNames().contains("Kraków"));
    }

    @Test
    public void sampleDataLoadsOnlyIntoEmptyDatabase() throws Exception {
        facade.loadSampleDataIfEmpty();
        assertEquals(2, facade.getBranches().size());

        facade.removeLaptop(idOf("T480"));
        facade.removeBranch("Kraków");
        facade.removeBranch("Gdańsk");
        facade.loadSampleDataIfEmpty();
        assertEquals(4, facade.getBranches().size());
        assertEquals(9, facade.getLaptops(null).size());
    }

    @Test
    public void searchTreatsWildcardsAndQuotesLiterally() throws Exception {
        assertEquals(0, facade.getLaptops(null, "%", null).size());
        assertEquals(0, facade.getLaptops(null, "_", null).size());
        assertEquals(0, facade.getLaptops(null, "' or '1'='1", null).size());
    }

    @Test
    public void ratingsAreCountedWithoutInflatingLaptopTotals() throws Exception {
        facade.addLaptop("Kraków", form("XPS", "Dell", LaptopCondition.DAMAGED, 2020, 800));
        facade.addRating("Kraków", 5, "super");
        facade.addRating("Kraków", 4, null);
        facade.addRating("Kraków", 0, "  ");

        StoreFacade.BranchRow krakow = facade.getBranches().get(1);
        assertEquals(3, krakow.ratingCount());
        assertEquals(3.0, krakow.averageRating(), 0.001);
        assertEquals(2, krakow.currentLoad());
        assertEquals(2000.0, krakow.totalValue(), 0.001);
        assertNull(facade.getBranches().get(0).averageRating());

        List<StoreFacade.RatingRow> ratings = facade.getRatings("Kraków");
        assertEquals("", ratings.get(0).comment());
        assertEquals("", ratings.get(1).comment());
        assertEquals(LocalDate.now(), ratings.get(2).date());

        expectError(() -> facade.addRating("Kraków", 6, ""));
        expectError(() -> facade.addRating("Kraków", -1, ""));
        expectError(() -> facade.addRating("Nigdzie", 3, ""));
    }

    @Test
    public void removingBranchRemovesItsRatings() throws Exception {
        facade.addRating("Gdańsk", 2, "");
        facade.removeBranch("Gdańsk");
        assertEquals(0, facade.getRatings("Gdańsk").size());
    }

    @Test
    public void statsAreGrouped() throws Exception {
        facade.addLaptop("Kraków", form("X1", "Lenovo", LaptopCondition.DAMAGED, 2020, 1800));
        facade.addLaptop("Gdańsk", form("XPS", "Dell", LaptopCondition.WORKING, 2020, 900));

        StoreFacade.LaptopStats krakow = facade.getLaptopStats("Kraków");
        assertEquals(List.of(new LaptopDao.BrandStat("Lenovo", 2L, 1500.0)), krakow.byBrand());
        assertEquals(Long.valueOf(1), krakow.byCondition().get(LaptopCondition.WORKING));
        assertEquals(Long.valueOf(0), krakow.byCondition().get(LaptopCondition.IN_REPAIR));

        StoreFacade.LaptopStats all = facade.getLaptopStats(null);
        assertEquals(2, all.byBrand().size());
        assertEquals(Long.valueOf(2), all.byCondition().get(LaptopCondition.WORKING));
    }

    @Test
    public void binaryStateRoundTrip() throws Exception {
        facade.addRating("Kraków", 4, "ok");
        List<StoreFacade.BranchRow> before = facade.getBranches();
        Path file = folder.getRoot().toPath().resolve("stan.bin");
        facade.saveState(file);

        facade.removeLaptop(idOf("T480"));
        facade.removeBranch("Kraków");
        facade.addBranch("Łódź", 3);
        facade.loadState(file);

        assertEquals(before, facade.getBranches());
        assertEquals("T480", facade.getLaptops("Kraków").get(0).model());
        assertEquals("ok", facade.getRatings("Kraków").get(0).comment());
    }

    @Test
    public void brokenBinaryFileLeavesDatabaseUntouched() throws Exception {
        expectError(() -> facade.loadState(write("stan.bin", "to nie jest stan")));
        assertEquals(1, facade.getLaptops("Kraków").size());
    }

    @Test
    public void csvRoundTripWithSpecialCharacters() throws Exception {
        String model = "Pro 13\", \"retina\"\nedycja";
        facade.addLaptop("Kraków", form(model, "Apple, Inc.", LaptopCondition.IN_REPAIR, 2020, 3499.99));
        facade.addRating("Kraków", 5, "");
        Path file = folder.getRoot().toPath().resolve("krakow.csv");
        facade.exportCsv("Kraków", file);
        assertTrue(Files.readString(file).startsWith(
                "oddzial,pojemnosc,model,marka,stan,rok,cena,ram_gb,bateria_procent\r\n"));

        facade.removeLaptop(idOf(model));
        facade.removeLaptop(idOf("T480"));
        assertEquals("Kraków", facade.importCsv(file));
        assertEquals(2, facade.getLaptops("Kraków").size());
        assertEquals(1, facade.getLaptops("Kraków", "apple, inc.", LaptopCondition.IN_REPAIR).size());
        assertEquals(3499.99, facade.getLaptops("Kraków", "retina", null).get(0).price(), 0.001);
        assertEquals(1, facade.getRatings("Kraków").size());

        // ponowny import tych samych danych nie może naruszyć UNIQUE
        facade.importCsv(file);
        assertEquals(2, facade.getLaptops("Kraków").size());
    }

    @Test
    public void csvOfEmptyBranchCreatesItAgain() throws Exception {
        Path file = folder.getRoot().toPath().resolve("gdansk.csv");
        facade.exportCsv("Gdańsk", file);
        facade.removeBranch("Gdańsk");
        facade.importCsv(file);
        assertTrue(facade.getBranchNames().contains("Gdańsk"));
        assertEquals(0, facade.getLaptops("Gdańsk").size());
    }

    @Test
    public void invalidCsvIsRejectedAndRolledBack() throws Exception {
        String header = "oddzial,pojemnosc,model,marka,stan,rok,cena,ram_gb,bateria_procent\n";
        String row = "Kraków,5,A,B,WORKING,2020,10.0,8,100\n";
        expectError(() -> facade.importCsv(write("a.csv", "")));
        expectError(() -> facade.importCsv(write("a.csv", "oddzial\nKraków\n")));
        expectError(() -> facade.importCsv(write("a.csv", header + row.replace("2020", "rok"))));
        expectError(() -> facade.importCsv(write("a.csv", header + row.replace("WORKING", ""))));
        expectError(() -> facade.importCsv(write("a.csv", header + row + row)));
        expectError(() -> facade.importCsv(write("a.csv", header + row + row.replace("Kraków", "Gdańsk"))));
        expectError(() -> facade.importCsv(write("a.csv", header + "\"Kraków,5")));
        assertEquals("T480", facade.getLaptops("Kraków").get(0).model());
        assertEquals(2, facade.getBranches().get(1).capacity());
    }

    private Path write(String name, String content) {
        try {
            return Files.writeString(new File(folder.getRoot(), name).toPath(), content, StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
