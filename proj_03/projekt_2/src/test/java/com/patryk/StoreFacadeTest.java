package com.patryk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.List;

import org.junit.Before;
import org.junit.Test;

public class StoreFacadeTest {

    private StoreFacade facade;

    @Before
    public void setUp() throws Exception {
        facade = new StoreFacade(false);
        facade.addBranch("Kraków", 2);
        facade.addBranch("Gdańsk", 1);
        facade.addLaptop("Kraków", form("T480", "Lenovo", LaptopCondition.WORKING, 2018, 1200));
    }

    private static StoreFacade.LaptopForm form(String model, String brand, LaptopCondition c, int year, double price) {
        return new StoreFacade.LaptopForm(model, brand, c, year, price, 8, 100);
    }

    private int idOf(String model) {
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
    public void branchesAreSortedAndCountLaptops() {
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
        int id = idOf("T480");
        facade.updateLaptop(id, LaptopCondition.IN_REPAIR, 2019, 999);
        StoreFacade.LaptopRow row = facade.getLaptops("Kraków").get(0);
        assertEquals(LaptopCondition.IN_REPAIR, row.condition());
        assertEquals(2019, row.year());
        assertEquals(999.0, row.price(), 0.001);
        assertEquals(id, row.id());
    }

    @Test
    public void transferMovesLaptopAndRespectsCapacity() throws Exception {
        int id = idOf("T480");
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

        int id = idOf("T480");
        facade.sellLaptop(id);
        expectError(() -> facade.sellLaptop(id));
        facade.removeLaptop(idOf("XPS"));
        facade.removeBranch("Kraków");
        assertFalse(facade.getBranchNames().contains("Kraków"));
    }

    @Test
    public void sampleDataLoads() {
        StoreFacade sample = new StoreFacade();
        assertTrue(sample.getBranches().size() >= 3);
        assertTrue(sample.getLaptopCount() > 0);
    }
}
