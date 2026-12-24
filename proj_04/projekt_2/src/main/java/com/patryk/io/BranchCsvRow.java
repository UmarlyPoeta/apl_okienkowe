package com.patryk.io;

import com.patryk.LaptopCondition;

/**
 * Wiersz pliku CSV: oddział i jeden z jego laptopów.
 * Pola laptopa są nullami, gdy oddział jest pusty. ID bez adnotacji, więc nie trafia do pliku.
 */
public record BranchCsvRow(
        Long laptopId,
        @CsvColumn("oddzial") String branch,
        @CsvColumn("pojemnosc") Integer capacity,
        @CsvColumn("model") String model,
        @CsvColumn("marka") String brand,
        @CsvColumn("stan") LaptopCondition condition,
        @CsvColumn("rok") Integer year,
        @CsvColumn("cena") Double price,
        @CsvColumn("ram_gb") Integer ramGb,
        @CsvColumn("bateria_procent") Integer batteryHealth
) {
    public boolean hasLaptop() {
        return model != null || brand != null || condition != null || year != null
                || price != null || ramGb != null || batteryHealth != null;
    }

    public boolean isLaptopComplete() {
        return model != null && brand != null && condition != null && year != null
                && price != null && ramGb != null && batteryHealth != null;
    }
}
